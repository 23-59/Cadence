package com.example.network

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.ensureActive

private const val CHUNKER_TAG = "AudioChunker"

data class AudioChunk(
    val file: File,
    val mimeType: String,
    val startMs: Long,
    val durationMs: Long,
    val isTemporary: Boolean,
    val overlapLeadingMs: Long = 0L,
    val speechProfile: ChunkSpeechProfile? = null
)

data class ChunkedAudioPlan(
    val chunks: List<AudioChunk>,
    val totalDurationMs: Long,
    val tempDir: File?
) {
    fun cleanup() {
        chunks.forEach { chunk ->
            if (chunk.isTemporary) {
                runCatching { chunk.file.delete() }
            }
        }
        tempDir?.let { dir ->
            runCatching { dir.deleteRecursively() }
        }
    }
}

data class LocalAudioEnvelope(
    val durationMs: Long,
    val speechProfile: ChunkSpeechProfile?
)

internal object AudioChunker {

    internal const val TARGET_SAMPLE_RATE = 24_000
    internal const val DEFAULT_CHUNK_OVERLAP_MS = 2_500L
    private const val CHANNELS_MONO = 1
    private const val BITS_PER_SAMPLE = 16
    private const val BYTES_PER_SAMPLE = 2
    private const val WAV_HEADER_SIZE = 44
    private const val FRAME_WINDOW_SAMPLES = 600 // 25 ms @ 24 kHz
    private const val FRAME_DURATION_MS = (FRAME_WINDOW_SAMPLES * 1000L) / TARGET_SAMPLE_RATE
    private const val CODEC_TIMEOUT_US = 10_000L

    /**
     * Performs a fast single-pass decode to compute exact audio duration and a 25 ms RMS
     * speech envelope without writing temporary WAV chunk files or slicing the recording.
     */
    suspend fun analyzeAudioEnvelope(audioFile: File): LocalAudioEnvelope {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(audioFile.absolutePath)
            val audioTrackIndex = findAudioTrackIndex(extractor)
            require(audioTrackIndex >= 0) { "No audio track found in ${audioFile.name}" }
            extractor.selectTrack(audioTrackIndex)

            val trackFormat = extractor.getTrackFormat(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Audio track missing MIME type")

            var sampleRate = trackFormat.getIntOrDefault(MediaFormat.KEY_SAMPLE_RATE, 44_100)
            var channelCount = trackFormat.getIntOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 1).coerceAtLeast(1)
            var pcmEncoding = trackFormat.getIntOrDefault(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)

            val resampler = AntiAliasedResampler(
                inputSampleRate = sampleRate,
                outputSampleRate = TARGET_SAMPLE_RATE
            )

            var totalSamples = 0L
            var windowSumSq = 0.0
            var windowCount = 0
            val frameRms = mutableListOf<Double>()

            fun pushOutSample(sample: Short) {
                totalSamples++
                val d = sample.toDouble()
                windowSumSq += d * d
                windowCount++
                if (windowCount >= FRAME_WINDOW_SAMPLES) {
                    frameRms.add(sqrt(windowSumSq / windowCount))
                    windowSumSq = 0.0
                    windowCount = 0
                }
            }

            fun processBuffer(buffer: ByteBuffer, offset: Int, size: Int) {
                if (size <= 0) return
                val dup = buffer.duplicate().apply {
                    position(offset)
                    limit(offset + size)
                    order(ByteOrder.LITTLE_ENDIAN)
                }
                resampler.updateInputSampleRate(sampleRate)
                decodeBufferToMonoSamples(
                    buffer = dup,
                    channelCount = channelCount,
                    pcmEncoding = pcmEncoding
                ) { monoSample ->
                    resampler.pushSample(monoSample) { outSample ->
                        pushOutSample(outSample)
                    }
                }
            }

            if (mime.equals(MediaFormat.MIMETYPE_AUDIO_RAW, ignoreCase = true)) {
                val maxInputSize = trackFormat.getIntOrDefault(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
                    .coerceIn(8 * 1024, 512 * 1024)
                val rawBuffer = ByteBuffer.allocateDirect(maxInputSize)
                while (true) {
                    coroutineContext.ensureActive()
                    rawBuffer.clear()
                    val sampleSize = extractor.readSampleData(rawBuffer, 0)
                    if (sampleSize < 0) break
                    processBuffer(rawBuffer, 0, sampleSize)
                    extractor.advance()
                }
            } else {
                codec = MediaCodec.createDecoderByType(mime).apply {
                    configure(trackFormat, null, null, 0)
                    start()
                }
                val bufferInfo = MediaCodec.BufferInfo()
                var sawInputEos = false
                var sawOutputEos = false
                while (!sawOutputEos) {
                    coroutineContext.ensureActive()
                    if (!sawInputEos) {
                        val inputIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (inputIndex >= 0) {
                            val inputBuffer = codec.getInputBuffer(inputIndex)
                            if (inputBuffer != null) {
                                inputBuffer.clear()
                                val sampleSize = extractor.readSampleData(inputBuffer, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(
                                        inputIndex,
                                        0,
                                        0,
                                        0L,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    sawInputEos = true
                                } else {
                                    val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                                    codec.queueInputBuffer(inputIndex, 0, sampleSize, ptsUs, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outputIndex = codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                    when {
                        outputIndex >= 0 -> {
                            val outputBuffer = codec.getOutputBuffer(outputIndex)
                            if (outputBuffer != null &&
                                bufferInfo.size > 0 &&
                                (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                processBuffer(outputBuffer, bufferInfo.offset, bufferInfo.size)
                            }
                            codec.releaseOutputBuffer(outputIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEos = true
                            }
                        }
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val updated = codec.outputFormat
                            sampleRate = updated.getIntOrDefault(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                            channelCount = updated.getIntOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channelCount).coerceAtLeast(1)
                            pcmEncoding = updated.getIntOrDefault(MediaFormat.KEY_PCM_ENCODING, pcmEncoding)
                        }
                        outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    }
                }
            }

            if (windowCount > 0) {
                frameRms.add(sqrt(windowSumSq / windowCount))
            }
            val totalMs = samplesInChunkToMs(totalSamples).coerceAtLeast(0L)
            val profile = if (totalMs > 0L && frameRms.isNotEmpty()) {
                AcousticTimestampCalibrator.buildSpeechProfileFromFrameRms(
                    frameRmsValues = frameRms,
                    frameDurationMs = FRAME_DURATION_MS,
                    chunkDurationMs = totalMs
                )
            } else {
                null
            }
            return LocalAudioEnvelope(durationMs = totalMs, speechProfile = profile)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    suspend fun chunkToWav(
        audioFile: File,
        cacheParentDir: File,
        minChunkMs: Long = 24_000L,
        targetChunkMs: Long = 32_000L,
        hardMaxChunkMs: Long = 40_000L,
        overlapMs: Long = DEFAULT_CHUNK_OVERLAP_MS
    ): ChunkedAudioPlan {
        val tempDir = File(cacheParentDir, "cadence_chunks_${UUID.randomUUID()}").apply { mkdirs() }
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var chunkWriter: WavChunkWriter? = null
        val completedChunks = mutableListOf<AudioChunk>()

        val overlapCapacitySamples = ((overlapMs.coerceAtLeast(0L) * TARGET_SAMPLE_RATE) / 1000L)
            .toInt()
            .coerceAtLeast(0)
        val overlapRing = if (overlapCapacitySamples > 0) ShortArray(overlapCapacitySamples) else ShortArray(0)
        var overlapRingWritePos = 0
        var overlapRingFilled = 0

        fun pushToOverlapRing(sample: Short) {
            if (overlapRing.isEmpty()) return
            overlapRing[overlapRingWritePos] = sample
            overlapRingWritePos = (overlapRingWritePos + 1) % overlapRing.size
            if (overlapRingFilled < overlapRing.size) {
                overlapRingFilled++
            }
        }

        try {
            extractor.setDataSource(audioFile.absolutePath)
            val audioTrackIndex = findAudioTrackIndex(extractor)
            require(audioTrackIndex >= 0) { "No audio track found in ${audioFile.name}" }
            extractor.selectTrack(audioTrackIndex)

            val trackFormat = extractor.getTrackFormat(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Audio track missing MIME type")

            var sampleRate = trackFormat.getIntOrDefault(MediaFormat.KEY_SAMPLE_RATE, 44_100)
            var channelCount = trackFormat.getIntOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 1).coerceAtLeast(1)
            var pcmEncoding = trackFormat.getIntOrDefault(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)

            val resampler = AntiAliasedResampler(
                inputSampleRate = sampleRate,
                outputSampleRate = TARGET_SAMPLE_RATE
            )

            var totalSamplesWritten = 0L
            var chunkStartSample = 0L
            var chunkOverlapLeadingSamples = 0L
            var chunkIndex = 0

            var windowSumSq = 0.0
            var windowCount = 0
            var consecutiveSilenceFrames = 0
            var speechRmsEma = 1200.0
            val chunkFrameRms = mutableListOf<Double>()

            fun computeSeedFrameRms(seedSamples: Int, startIdx: Int) {
                chunkFrameRms.clear()
                var accSq = 0.0
                var count = 0
                for (i in 0 until seedSamples) {
                    val s = overlapRing[(startIdx + i) % overlapRing.size].toDouble()
                    accSq += s * s
                    count++
                    if (count >= FRAME_WINDOW_SAMPLES) {
                        chunkFrameRms.add(sqrt(accSq / count))
                        accSq = 0.0
                        count = 0
                    }
                }
                if (count > 0) {
                    chunkFrameRms.add(sqrt(accSq / count))
                }
            }

            fun ensureChunkOpen(): WavChunkWriter {
                chunkWriter?.let { return it }
                val file = File(tempDir, "chunk_%03d.wav".format(chunkIndex++))
                val writer = WavChunkWriter(file, TARGET_SAMPLE_RATE, CHANNELS_MONO, BITS_PER_SAMPLE)
                val seedSamples = if (completedChunks.isNotEmpty() && overlapRingFilled > 0) {
                    overlapRingFilled.coerceAtMost(overlapRing.size)
                } else {
                    0
                }
                if (seedSamples > 0) {
                    val startIdx = if (overlapRingFilled < overlapRing.size) {
                        0
                    } else {
                        overlapRingWritePos
                    }
                    for (i in 0 until seedSamples) {
                        val s = overlapRing[(startIdx + i) % overlapRing.size]
                        writer.writeSample(s)
                    }
                    computeSeedFrameRms(seedSamples, startIdx)
                } else {
                    chunkFrameRms.clear()
                }
                chunkOverlapLeadingSamples = seedSamples.toLong()
                chunkStartSample = (totalSamplesWritten - seedSamples.toLong()).coerceAtLeast(0L)
                consecutiveSilenceFrames = 0
                windowSumSq = 0.0
                windowCount = 0
                chunkWriter = writer
                return writer
            }

            fun closeCurrentChunk() {
                val writer = chunkWriter ?: return
                chunkWriter = null
                if (windowCount > 0) {
                    chunkFrameRms.add(sqrt(windowSumSq / windowCount))
                    windowSumSq = 0.0
                    windowCount = 0
                }
                val samplesInChunk = writer.samplesWritten
                writer.close()
                if (samplesInChunk > 0L) {
                    val startMs = samplesInChunkToMs(chunkStartSample)
                    val durationMs = samplesInChunkToMs(samplesInChunk).coerceAtLeast(1L)
                    val leadingOverlapMs = samplesInChunkToMs(chunkOverlapLeadingSamples)
                    val speechProfile = AcousticTimestampCalibrator.buildSpeechProfileFromFrameRms(
                        frameRmsValues = chunkFrameRms,
                        frameDurationMs = FRAME_DURATION_MS,
                        chunkDurationMs = durationMs
                    )
                    completedChunks.add(
                        AudioChunk(
                            file = writer.file,
                            mimeType = "audio/wav",
                            startMs = startMs,
                            durationMs = durationMs,
                            isTemporary = true,
                            overlapLeadingMs = leadingOverlapMs,
                            speechProfile = speechProfile
                        )
                    )
                } else {
                    runCatching { writer.file.delete() }
                }
                chunkFrameRms.clear()
            }

            fun emitResampledPcm(sample: Short) {
                val writer = ensureChunkOpen()
                writer.writeSample(sample)
                pushToOverlapRing(sample)
                totalSamplesWritten++

                val s = sample.toDouble()
                windowSumSq += s * s
                windowCount++
                if (windowCount >= FRAME_WINDOW_SAMPLES) {
                    val rms = sqrt(windowSumSq / windowCount)
                    chunkFrameRms.add(rms)
                    windowSumSq = 0.0
                    windowCount = 0

                    if (rms > 240.0) {
                        speechRmsEma = speechRmsEma * 0.92 + rms * 0.08
                    }
                    val silenceThreshold = maxOf(180.0, speechRmsEma * 0.14)
                    val dipThreshold = maxOf(360.0, speechRmsEma * 0.45)

                    if (rms < silenceThreshold) {
                        consecutiveSilenceFrames++
                    } else {
                        consecutiveSilenceFrames = 0
                    }

                    val currentChunkMs = samplesInChunkToMs(writer.samplesWritten)
                    val shouldSplit = when {
                        currentChunkMs >= hardMaxChunkMs -> true
                        currentChunkMs >= targetChunkMs && rms < dipThreshold -> true
                        currentChunkMs >= minChunkMs && consecutiveSilenceFrames >= 3 -> true
                        else -> false
                    }
                    if (shouldSplit) {
                        closeCurrentChunk()
                    }
                }
            }

            fun processDecodedBuffer(
                buffer: ByteBuffer,
                offset: Int,
                size: Int
            ) {
                if (size <= 0) return
                val dup = buffer.duplicate().apply {
                    position(offset)
                    limit(offset + size)
                    order(ByteOrder.LITTLE_ENDIAN)
                }
                resampler.updateInputSampleRate(sampleRate)
                decodeBufferToMonoSamples(
                    buffer = dup,
                    channelCount = channelCount,
                    pcmEncoding = pcmEncoding
                ) { monoSample ->
                    resampler.pushSample(monoSample) { outSample ->
                        emitResampledPcm(outSample)
                    }
                }
            }

            if (mime.equals(MediaFormat.MIMETYPE_AUDIO_RAW, ignoreCase = true)) {
                val maxInputSize = trackFormat.getIntOrDefault(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
                    .coerceIn(8 * 1024, 512 * 1024)
                val rawBuffer = ByteBuffer.allocateDirect(maxInputSize)
                while (true) {
                    coroutineContext.ensureActive()
                    rawBuffer.clear()
                    val sampleSize = extractor.readSampleData(rawBuffer, 0)
                    if (sampleSize < 0) break
                    processDecodedBuffer(rawBuffer, 0, sampleSize)
                    extractor.advance()
                }
            } else {
                codec = MediaCodec.createDecoderByType(mime).apply {
                    configure(trackFormat, null, null, 0)
                    start()
                }
                val bufferInfo = MediaCodec.BufferInfo()
                var sawInputEos = false
                var sawOutputEos = false

                while (!sawOutputEos) {
                    coroutineContext.ensureActive()
                    if (!sawInputEos) {
                        val inputIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (inputIndex >= 0) {
                            val inputBuffer = codec.getInputBuffer(inputIndex)
                            if (inputBuffer != null) {
                                inputBuffer.clear()
                                val sampleSize = extractor.readSampleData(inputBuffer, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(
                                        inputIndex,
                                        0,
                                        0,
                                        0L,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    sawInputEos = true
                                } else {
                                    val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                                    codec.queueInputBuffer(inputIndex, 0, sampleSize, ptsUs, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outputIndex = codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                    when {
                        outputIndex >= 0 -> {
                            val outputBuffer = codec.getOutputBuffer(outputIndex)
                            if (outputBuffer != null &&
                                bufferInfo.size > 0 &&
                                (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                processDecodedBuffer(outputBuffer, bufferInfo.offset, bufferInfo.size)
                            }
                            codec.releaseOutputBuffer(outputIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEos = true
                            }
                        }
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val updated = codec.outputFormat
                            sampleRate = updated.getIntOrDefault(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                            channelCount = updated.getIntOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channelCount).coerceAtLeast(1)
                            pcmEncoding = updated.getIntOrDefault(MediaFormat.KEY_PCM_ENCODING, pcmEncoding)
                        }
                        outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    }
                }
            }

            closeCurrentChunk()

            if (completedChunks.isEmpty()) {
                throw IllegalStateException("Decoded audio produced zero PCM samples")
            }

            // Merge a tiny trailing tail (< overlap + 4s) into the preceding chunk when safe
            if (completedChunks.size >= 2) {
                val last = completedChunks.last()
                val uniqueTailMs = (last.durationMs - last.overlapLeadingMs).coerceAtLeast(0L)
                if (uniqueTailMs < 4_000L) {
                    val tail = completedChunks.removeAt(completedChunks.lastIndex)
                    val prev = completedChunks.removeAt(completedChunks.lastIndex)
                    val tailSkipBytes = ((tail.overlapLeadingMs * TARGET_SAMPLE_RATE) / 1000L) * BYTES_PER_SAMPLE
                    val mergedFile = File(tempDir, "chunk_merged_%03d.wav".format(chunkIndex++))
                    if (appendWavFiles(prev.file, tail.file, mergedFile, secondSkipDataBytes = tailSkipBytes)) {
                        runCatching { prev.file.delete() }
                        runCatching { tail.file.delete() }
                        val mergedDurationMs = prev.durationMs + uniqueTailMs
                        completedChunks.add(
                            AudioChunk(
                                file = mergedFile,
                                mimeType = "audio/wav",
                                startMs = prev.startMs,
                                durationMs = mergedDurationMs,
                                isTemporary = true,
                                overlapLeadingMs = prev.overlapLeadingMs,
                                speechProfile = analyzeWavSpeechProfile(mergedFile, TARGET_SAMPLE_RATE, mergedDurationMs)
                            )
                        )
                    } else {
                        completedChunks.add(prev)
                        completedChunks.add(tail)
                    }
                }
            }

            val totalMs = samplesInChunkToMs(totalSamplesWritten)
            Log.d(CHUNKER_TAG, "Chunked ${audioFile.name} into ${completedChunks.size} 24kHz WAV segments (${totalMs}ms)")
            return ChunkedAudioPlan(
                chunks = completedChunks,
                totalDurationMs = totalMs,
                tempDir = tempDir
            )
        } catch (t: Throwable) {
            runCatching { chunkWriter?.close() }
            completedChunks.forEach { runCatching { it.file.delete() } }
            runCatching { tempDir.deleteRecursively() }
            throw t
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * Splits an existing mono 16-bit WAV chunk in half near the quietest midpoint,
     * reading the actual WAV header sample rate and optionally adding an overlap tail
     * so overly dense speech segments can self-heal without clipping words.
     */
    fun splitWavChunkInHalf(
        chunk: AudioChunk,
        outputDir: File,
        overlapMs: Long = 0L
    ): List<AudioChunk>? {
        if (!chunk.mimeType.equals("audio/wav", ignoreCase = true) || !chunk.file.exists()) {
            return null
        }
        val wavSampleRate = readWavSampleRate(chunk.file) ?: TARGET_SAMPLE_RATE
        val totalDataBytes = (chunk.file.length() - WAV_HEADER_SIZE).coerceAtLeast(0L)
        val totalSamples = totalDataBytes / BYTES_PER_SAMPLE
        if (totalSamples < wavSampleRate * 10L) return null

        return runCatching {
            val midSample = totalSamples / 2L
            val searchRadiusSamples = minOf(totalSamples / 6L, wavSampleRate * 10L)
            val searchStart = (midSample - searchRadiusSamples).coerceAtLeast(wavSampleRate * 3L)
            val searchEnd = (midSample + searchRadiusSamples).coerceAtMost(totalSamples - wavSampleRate * 3L)

            val splitSample = findQuietestSamplePoint(
                wavFile = chunk.file,
                startSample = searchStart,
                endSample = searchEnd,
                fallbackSample = midSample
            )

            val overlapSamples = ((overlapMs.coerceAtLeast(0L) * wavSampleRate) / 1000L)
                .coerceAtMost(splitSample)
            val part2StartSample = (splitSample - overlapSamples).coerceAtLeast(0L)

            val part1File = File(outputDir, "split_a_${UUID.randomUUID()}.wav")
            val part2File = File(outputDir, "split_b_${UUID.randomUUID()}.wav")

            copyWavSampleRange(chunk.file, part1File, wavSampleRate, 0L, splitSample)
            copyWavSampleRange(chunk.file, part2File, wavSampleRate, part2StartSample, totalSamples - part2StartSample)

            val totalMs = samplesToMs(totalSamples, wavSampleRate).coerceAtLeast(1L)
            val dur1 = samplesToMs(splitSample, wavSampleRate).coerceAtLeast(1L)
            val secondLeadMs = if (part2StartSample < splitSample) {
                samplesToMs(splitSample - part2StartSample, wavSampleRate)
            } else {
                0L
            }
            val dur2 = (totalMs - dur1 + secondLeadMs).coerceAtLeast(1L)
            listOf(
                AudioChunk(
                    file = part1File,
                    mimeType = "audio/wav",
                    startMs = chunk.startMs,
                    durationMs = dur1,
                    isTemporary = true,
                    overlapLeadingMs = chunk.overlapLeadingMs,
                    speechProfile = analyzeWavSpeechProfile(part1File, wavSampleRate, dur1)
                ),
                AudioChunk(
                    file = part2File,
                    mimeType = "audio/wav",
                    startMs = chunk.startMs + dur1 - secondLeadMs,
                    durationMs = dur2,
                    isTemporary = true,
                    overlapLeadingMs = secondLeadMs,
                    speechProfile = analyzeWavSpeechProfile(part2File, wavSampleRate, dur2)
                )
            )
        }.getOrNull()
    }

    internal fun analyzeWavSpeechProfile(
        wavFile: File,
        sampleRate: Int,
        durationMs: Long
    ): ChunkSpeechProfile? {
        if (!wavFile.exists() || wavFile.length() <= WAV_HEADER_SIZE || sampleRate <= 0 || durationMs <= 0L) {
            return null
        }
        return runCatching {
            val frameSamples = ((sampleRate * 25L) / 1000L).toInt().coerceAtLeast(160)
            val frameBytes = frameSamples * BYTES_PER_SAMPLE
            val buf = ByteArray(frameBytes)
            val frameRms = mutableListOf<Double>()
            FileInputStream(wavFile).use { fis ->
                var skipped = 0L
                while (skipped < WAV_HEADER_SIZE) {
                    val s = fis.skip(WAV_HEADER_SIZE - skipped)
                    if (s <= 0L) break
                    skipped += s
                }
                while (true) {
                    val read = fis.read(buf)
                    if (read < BYTES_PER_SAMPLE) break
                    val samplesRead = read / BYTES_PER_SAMPLE
                    var sumSq = 0.0
                    for (i in 0 until samplesRead) {
                        val lo = buf[i * 2].toInt() and 0xFF
                        val hi = buf[i * 2 + 1].toInt()
                        val sample = ((hi shl 8) or lo).toShort().toDouble()
                        sumSq += sample * sample
                    }
                    frameRms.add(sqrt(sumSq / samplesRead))
                }
            }
            AcousticTimestampCalibrator.buildSpeechProfileFromFrameRms(
                frameRmsValues = frameRms,
                frameDurationMs = 25L,
                chunkDurationMs = durationMs
            )
        }.getOrNull()
    }

    private fun readWavSampleRate(wavFile: File): Int? {
        if (wavFile.length() < WAV_HEADER_SIZE) return null
        return runCatching {
            RandomAccessFile(wavFile, "r").use { raf ->
                val header = ByteArray(WAV_HEADER_SIZE)
                if (raf.read(header) < WAV_HEADER_SIZE) return@use null
                val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                bb.position(24)
                val sr = bb.int
                if (sr in 8_000..192_000) sr else null
            }
        }.getOrNull()
    }

    private fun findQuietestSamplePoint(
        wavFile: File,
        startSample: Long,
        endSample: Long,
        fallbackSample: Long
    ): Long {
        if (endSample <= startSample + FRAME_WINDOW_SAMPLES) return fallbackSample
        var bestSample = fallbackSample
        var bestEnergy = Double.MAX_VALUE
        RandomAccessFile(wavFile, "r").use { raf ->
            val buf = ByteArray(FRAME_WINDOW_SAMPLES * BYTES_PER_SAMPLE)

            fun measureFrameRms(frameStartSample: Long): Double {
                val safeStart = frameStartSample.coerceAtLeast(0L)
                raf.seek(WAV_HEADER_SIZE + safeStart * BYTES_PER_SAMPLE)
                val read = raf.read(buf)
                if (read < BYTES_PER_SAMPLE) return Double.MAX_VALUE
                val samplesRead = read / BYTES_PER_SAMPLE
                var sumSq = 0.0
                for (i in 0 until samplesRead) {
                    val lo = buf[i * 2].toInt() and 0xFF
                    val hi = buf[i * 2 + 1].toInt()
                    val s = ((hi shl 8) or lo).toShort().toDouble()
                    sumSq += s * s
                }
                return sumSq / samplesRead
            }

            // Evaluate the midpoint first; if it is already quiet or ties with neighbors, keep the balanced split.
            bestEnergy = measureFrameRms((fallbackSample - FRAME_WINDOW_SAMPLES / 2L).coerceIn(startSample, endSample))
            if (bestEnergy <= 1.0) {
                return fallbackSample
            }

            var cursor = startSample
            while (cursor + FRAME_WINDOW_SAMPLES <= endSample) {
                val rms = measureFrameRms(cursor)
                val candidate = cursor + FRAME_WINDOW_SAMPLES / 2L
                val isCloserToMid = kotlin.math.abs(candidate - fallbackSample) <
                    kotlin.math.abs(bestSample - fallbackSample)
                if (rms < bestEnergy || (rms == bestEnergy && isCloserToMid)) {
                    bestEnergy = rms
                    bestSample = candidate
                }
                cursor += FRAME_WINDOW_SAMPLES
            }
        }
        return bestSample
    }

    private fun copyWavSampleRange(
        sourceWav: File,
        destWav: File,
        sampleRate: Int,
        startSample: Long,
        sampleCount: Long
    ) {
        val byteCount = sampleCount * BYTES_PER_SAMPLE
        RandomAccessFile(sourceWav, "r").use { src ->
            src.seek(WAV_HEADER_SIZE + startSample * BYTES_PER_SAMPLE)
            WavChunkWriter(destWav, sampleRate, CHANNELS_MONO, BITS_PER_SAMPLE).use { writer ->
                val buf = ByteArray(16 * 1024)
                var remaining = byteCount
                while (remaining > 0L) {
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val read = src.read(buf, 0, toRead)
                    if (read <= 0) break
                    writer.writeRawLittleEndianPcm(buf, read)
                    remaining -= read
                }
            }
        }
    }

    private fun appendWavFiles(
        first: File,
        second: File,
        dest: File,
        secondSkipDataBytes: Long = 0L
    ): Boolean {
        return runCatching {
            val data1 = (first.length() - WAV_HEADER_SIZE).coerceAtLeast(0L)
            val safeSkip2 = secondSkipDataBytes.coerceAtLeast(0L) - (secondSkipDataBytes.coerceAtLeast(0L) % BYTES_PER_SAMPLE)
            val data2 = (second.length() - WAV_HEADER_SIZE - safeSkip2).coerceAtLeast(0L)
            WavChunkWriter(dest, TARGET_SAMPLE_RATE, CHANNELS_MONO, BITS_PER_SAMPLE).use { writer ->
                val buf = ByteArray(16 * 1024)
                listOf(Triple(first, 0L, data1), Triple(second, safeSkip2, data2)).forEach { (srcFile, extraSkip, dataLen) ->
                    FileInputStream(srcFile).use { fis ->
                        val targetSkip = WAV_HEADER_SIZE + extraSkip
                        var skipped = 0L
                        while (skipped < targetSkip) {
                            val s = fis.skip(targetSkip - skipped)
                            if (s <= 0L) break
                            skipped += s
                        }
                        var remaining = dataLen
                        while (remaining > 0L) {
                            val read = fis.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                            if (read <= 0) break
                            writer.writeRawLittleEndianPcm(buf, read)
                            remaining -= read
                        }
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun samplesInChunkToMs(samples: Long): Long =
        samplesToMs(samples, TARGET_SAMPLE_RATE)

    private fun samplesToMs(samples: Long, sampleRate: Int): Long =
        (samples * 1000L) / sampleRate.coerceAtLeast(1)

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return -1
    }

    private fun MediaFormat.getIntOrDefault(key: String, defaultValue: Int): Int =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(defaultValue) else defaultValue

    private inline fun decodeBufferToMonoSamples(
        buffer: ByteBuffer,
        channelCount: Int,
        pcmEncoding: Int,
        onSample: (Float) -> Unit
    ) {
        when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val floatCount = buffer.remaining() / 4
                val frameCount = floatCount / channelCount
                for (f in 0 until frameCount) {
                    var sum = 0f
                    for (c in 0 until channelCount) {
                        sum += buffer.float * 32767f
                    }
                    onSample((sum / channelCount).coerceIn(-32768f, 32767f))
                }
            }
            AudioFormat.ENCODING_PCM_8BIT -> {
                val frameCount = buffer.remaining() / channelCount
                for (f in 0 until frameCount) {
                    var sum = 0f
                    for (c in 0 until channelCount) {
                        val unsigned = buffer.get().toInt() and 0xFF
                        sum += ((unsigned - 128) shl 8).toFloat()
                    }
                    onSample((sum / channelCount).coerceIn(-32768f, 32767f))
                }
            }
            else -> {
                val shortCount = buffer.remaining() / 2
                val frameCount = shortCount / channelCount
                for (f in 0 until frameCount) {
                    var sum = 0f
                    for (c in 0 until channelCount) {
                        sum += buffer.short.toFloat()
                    }
                    onSample((sum / channelCount).coerceIn(-32768f, 32767f))
                }
            }
        }
    }

    /**
     * Windowed-sinc FIR low-pass anti-aliasing prefilter paired with linear interpolation.
     * Prevents high-frequency sibilants (/s/, /f/, /th/) from aliasing into lower frequencies
     * when downsampling 44.1/48 kHz sources to 24 kHz.
     */
    private class AntiAliasedResampler(
        private var inputSampleRate: Int,
        private val outputSampleRate: Int
    ) {
        private val taps = 17
        private val halfTaps = taps / 2
        private val kernel = FloatArray(taps)
        private val ring = FloatArray(taps)
        private var ringIdx = 0
        private var configuredInputRate = -1

        private var hasPrev = false
        private var prevFiltered = 0f
        private var phase = 0.0

        init {
            rebuildKernel(inputSampleRate)
        }

        fun updateInputSampleRate(newRate: Int) {
            if (newRate > 0 && newRate != inputSampleRate) {
                inputSampleRate = newRate
                rebuildKernel(newRate)
            }
        }

        private fun rebuildKernel(inRate: Int) {
            if (inRate == configuredInputRate) return
            configuredInputRate = inRate
            if (inRate <= outputSampleRate) {
                kernel.fill(0f)
                kernel[halfTaps] = 1f
                return
            }
            // Windowed-sinc low-pass at 0.45 * outputSampleRate (Hamming window)
            val cutoffNormalized = (0.45 * outputSampleRate.toDouble()) / inRate.toDouble()
            var sum = 0.0
            for (i in 0 until taps) {
                val n = i - halfTaps
                val sinc = if (n == 0) {
                    2.0 * cutoffNormalized
                } else {
                    val x = Math.PI * 2.0 * cutoffNormalized * n
                    kotlin.math.sin(x) / (Math.PI * n)
                }
                val hamming = 0.54 - 0.46 * kotlin.math.cos((2.0 * Math.PI * i) / (taps - 1))
                val coeff = sinc * hamming
                kernel[i] = coeff.toFloat()
                sum += coeff
            }
            if (sum > 0.0) {
                for (i in 0 until taps) {
                    kernel[i] = (kernel[i] / sum).toFloat()
                }
            }
        }

        private fun filterSample(raw: Float): Float {
            if (inputSampleRate <= outputSampleRate) return raw
            ring[ringIdx] = raw
            var acc = 0f
            var idx = ringIdx
            for (k in 0 until taps) {
                acc += ring[idx] * kernel[k]
                idx = if (idx == 0) taps - 1 else idx - 1
            }
            ringIdx = (ringIdx + 1) % taps
            return acc
        }

        inline fun pushSample(rawSample: Float, onOutput: (Short) -> Unit) {
            val sample = filterSample(rawSample)
            if (inputSampleRate == outputSampleRate) {
                onOutput(sample.roundToInt().coerceIn(-32768, 32767).toShort())
                prevFiltered = sample
                hasPrev = true
                return
            }
            if (!hasPrev) {
                prevFiltered = sample
                hasPrev = true
                onOutput(sample.roundToInt().coerceIn(-32768, 32767).toShort())
                return
            }
            val step = inputSampleRate.toDouble() / outputSampleRate.toDouble()
            while (phase < 1.0) {
                val interpolated = prevFiltered + ((sample - prevFiltered) * phase.toFloat())
                onOutput(interpolated.roundToInt().coerceIn(-32768, 32767).toShort())
                phase += step
            }
            phase -= 1.0
            prevFiltered = sample
        }
    }

    private class WavChunkWriter(
        val file: File,
        private val sampleRate: Int,
        private val channels: Int,
        private val bitsPerSample: Int
    ) : AutoCloseable {
        private val stream = BufferedOutputStream(FileOutputStream(file), 32 * 1024)
        var samplesWritten: Long = 0L
            private set
        private var closed = false

        init {
            stream.write(ByteArray(WAV_HEADER_SIZE))
        }

        fun writeSample(sample: Short) {
            val v = sample.toInt()
            stream.write(v and 0xFF)
            stream.write((v ushr 8) and 0xFF)
            samplesWritten++
        }

        fun writeRawLittleEndianPcm(bytes: ByteArray, length: Int) {
            val usable = length - (length % BYTES_PER_SAMPLE)
            if (usable <= 0) return
            stream.write(bytes, 0, usable)
            samplesWritten += usable / BYTES_PER_SAMPLE
        }

        override fun close() {
            if (closed) return
            closed = true
            stream.flush()
            stream.close()
            patchHeader()
        }

        private fun patchHeader() {
            val dataBytes = samplesWritten * channels * (bitsPerSample / 8)
            val byteRate = sampleRate * channels * (bitsPerSample / 8)
            val blockAlign = channels * (bitsPerSample / 8)
            val header = ByteBuffer.allocate(WAV_HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt((36L + dataBytes).toInt())
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1.toShort()) // PCM
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign.toShort())
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataBytes.toInt())
            }.array()
            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(0L)
                raf.write(header)
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.LocalIsPersianLocale
import com.example.ui.theme.MeshAmber
import com.example.ui.theme.VazirmatnFontFamily
import com.example.ui.theme.containsPersianOrArabic
import com.example.ui.theme.parseHexColor
import java.io.File
import kotlin.math.abs

@Composable
fun BookCoverArt(
    title: String,
    author: String,
    coverDrawableName: String?,
    customCoverPath: String?,
    accentColorHex: Long,
    secondaryColorHex: Long,
    modifier: Modifier = Modifier,
    showTextOverlay: Boolean = false
) {
    val shape = RoundedCornerShape(
        topStart = 7.dp,
        bottomStart = 7.dp,
        topEnd = 18.dp,
        bottomEnd = 18.dp
    )
    val accent = parseHexColor(accentColorHex)
    val secondary = parseHexColor(secondaryColorHex)
    val customFile = customCoverPath?.let { File(it) }?.takeIf { it.exists() }
    val seed = abs((title + author).hashCode())

    Box(
        modifier = modifier
            .clip(shape)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.42f),
                        Color.White.copy(alpha = 0.08f)
                    )
                ),
                shape = shape
            )
    ) {
        if (customFile != null) {
            AsyncImage(
                model = customFile,
                contentDescription = stringResource(R.string.book_cover_art_cd, title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.14f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.52f)
                            )
                        )
                    )
            )
        } else {
            // Luminous Liquid-Glass Folio Binding with mesh-orb glow & acoustic rings
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                secondary,
                                secondary.copy(alpha = 0.92f),
                                accent.copy(alpha = 0.80f)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(550f, 820f)
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * (0.68f + (seed % 14) * 0.01f)
                    val cy = size.height * 0.32f
                    val baseR = size.minDimension * 0.22f

                    // Warm sunset radial orb glow inside the glass cover
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                MeshAmber.copy(alpha = 0.48f),
                                accent.copy(alpha = 0.34f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = size.maxDimension * 0.72f
                        ),
                        radius = size.maxDimension * 0.72f,
                        center = Offset(cx, cy)
                    )

                    // Frosted concentric acoustic rings
                    for (i in 1..4) {
                        drawCircle(
                            color = Color.White.copy(alpha = (0.34f - i * 0.065f).coerceAtLeast(0.06f)),
                            radius = baseR * i * 0.72f,
                            center = Offset(cx, cy),
                            style = Stroke(width = if (i == 1) 2.2f else 1.2f)
                        )
                    }

                    // Specular diagonal glass sheen
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width * 0.7f, size.height * 0.5f)
                        )
                    )
                }
            }
        }

        // Tactile left glass-spine groove
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(10.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.38f),
                            Color.White.copy(alpha = 0.24f),
                            Color.Black.copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    )
                )
        )

        if (showTextOverlay && customFile == null) {
            val isPersianText = LocalIsPersianLocale.current ||
                containsPersianOrArabic(title) ||
                containsPersianOrArabic(author)
            val titleFont = if (isPersianText) VazirmatnFontFamily else FrauncesFontFamily
            val authorFont = if (isPersianText) VazirmatnFontFamily else MaterialTheme.typography.labelSmall.fontFamily
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 15.dp, end = 12.dp, top = 13.dp, bottom = 13.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .height(3.dp)
                        .width(24.dp)
                        .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(2.dp))
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = title,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        lineHeight = if (isPersianText) 19.sp else 17.sp,
                        letterSpacing = if (isPersianText) 0.sp else (-0.2).sp,
                        color = Color.White,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isPersianText) author else author.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = authorFont,
                        fontSize = 9.sp,
                        letterSpacing = if (isPersianText) 0.sp else 0.5.sp,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

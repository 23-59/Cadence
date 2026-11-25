package com.example.data.local

data class DemoBookSpec(
    val book: BookEntity,
    val words: List<SyncedWordEntity>
)

object DemoIntroBook {

    fun build(isPersian: Boolean): DemoBookSpec {
        val rawBody = if (isPersian) PERSIAN_BODY else ENGLISH_BODY
        val words = TextWordTokenizer.tokenizePlainText(rawBody)
        val book = BookEntity(
            title = if (isPersian) "به کدنس خوش آمدید" else "Welcome to Cadence",
            author = if (isPersian) "راهنمای استودیو کدنس" else "Cadence Studio Guide",
            subtitle = if (isPersian) {
                "تور تعاملی و نسخه نمایشی برنامه • ${words.size} کلمه"
            } else {
                "Interactive Tour & App Guide • ${words.size} words"
            },
            accentColorHex = 0xFFF43F8EL,
            secondaryColorHex = 0xFF2E1033L,
            audioFilePath = null,
            sourceType = BookSourceType.DEMO_GUIDE,
            durationMs = 0L,
            lastPositionMs = 0L,
            lastWordIndex = 0,
            lastReadAt = 0L,
            wordCount = words.size
        )
        return DemoBookSpec(book = book, words = words)
    }

    private val ENGLISH_BODY = """
Welcome to Cadence, a liquid-glass reading and listening sanctuary built for deep focus, effortless navigation, and word-by-word harmony. This interactive guide introduces every capability of your studio while letting you test them right here on the page.

Try long-pressing any word in this paragraph right now. A floating frosted glass bar appears above your thumb with instant actions: ask Gemini to explain the word in context, clip the surrounding sentence as a quote in your Vault, or drop a bookmark so you can jump back anytime.

Notice how your reading progress flows automatically as you scroll. Leave this book at any paragraph and return from your Shelf later—Cadence saves your exact word position locally so you resume seamlessly right where your eyes left off.

While you read or listen, Cadence quietly tracks your reading rhythm. Open Reading Insights from the top of your Shelf to review total time spent, words processed, your average reading pace in words per minute, a seven-day activity chart, and a breakdown across Voice Synced and Silent sessions.

Visit the Studio tab below to craft your own library. Import digital PDFs or plain text files completely offline, extract scanned book pages with Gemini Vision OCR, or drop in an MP3, M4A, or WAV narration track to transcribe and synchronize every spoken word automatically.

When a volume includes narration, the frosted waveform deck unlocks at the bottom of the reader. Tap any word in the prose to jump playback to that exact millisecond, switch smoothly between 0.5x, 1x, 1.5x, and 2x speeds, or enable the sleep timer before winding down. You can even tap Attach Audio below to pair a track with this very guide.

Finally, make the space unmistakably yours. Tap the AI pill above to ask the Gemini Reader Companion for summaries or key takeaways, or open the Appearance menu to customize mesh color palettes, Daylight Pearl or Warm Parchment surfaces, typography scale, and instant English or Persian switching with native Vazirmatn lettering.
    """.trimIndent()

    private val PERSIAN_BODY = """
به کدنس خوش آمدید؛ یک فضای مطالعه و شنیدار شیشه‌ای که برای تمرکز عمیق، مطالعه بی‌وقفه و هماهنگی دقیق میان متن و صدا طراحی شده است. این کتابچه تعاملی تمام قابلیت‌های برنامه را به شما معرفی می‌کند و می‌توانید همین حالا هر بخش را روی همین صفحه امتحان کنید.

همین الان انگشت خود را روی یکی از کلمات این بند نگه دارید. نوار شیشه‌ای شناور بلافاصله ظاهر می‌شود تا با یک لمس بتوانید توضیح هوشمند کلمه را در بافت جمله از جمینای بگیرید، جمله را به عنوان بریده در گنجینه ذخیره کنید یا نشانک بگذارید تا بعداً دقیقاً به همین نقطه برگردید.

با پیمایش در متن، پیشرفت مطالعه شما به‌طور خودکار ثبت می‌شود. هر زمان که این راهنما را ببندید و دوباره از قفسه باز کنید، کدنس آخرین کلمه و موقعیت دقیق مطالعه شما را در پایگاه‌داده ذخیره کرده است و همان‌جا ادامه می‌دهد.

در حین مطالعه متنی یا گوش دادن به کتاب، کدنس ریتم مطالعه شما را نیز دنبال می‌کند. از بالای صفحه قفسه وارد بخش گزارش مطالعه شوید تا مجموع زمان مطالعه، تعداد کلمات خوانده‌شده، سرعت میانگین بر حسب کلمه در دقیقه، نمودار هفت‌روزه و تفکیک مطالعه متنی و صوتی را ببینید.

برای ساخت کتابخانه شخصی خود به تب استودیو در پایین بروید. می‌توانید فایل‌های PDF و متنی را به‌صورت کاملاً آفلاین وارد کنید، متن صفحات اسکن‌شده را با بینایی جمینای استخراج کنید یا یک فایل صوتی MP3 و WAV بیفزایید تا تمام کلمات گفتار با متن همگام شوند.

در کتاب‌های همگام با صدا، نوار موج صوتی در پایین صفحه باز می‌شود؛ با لمس هر کلمه صدا به همان لحظه می‌پرد، سرعت پخش را به سادگی میان ۰٫۵x، ۱x، ۱٫۵x و ۲x تغییر می‌دهید و می‌توانید زمان‌سنج خواب را فعال کنید. حتی همین حالا هم می‌توانید با دکمه افزودن صدا در پایین، یک فایل صوتی را به همین راهنما متصل کنید.

در پایان، ظاهر برنامه را مطابق سلیقه خود بچینید. از نوار بالا دکمه هوش را برای گفت‌وگو و خلاصه‌سازی با همراه جمینای لمس کنید، یا در تنظیمات ظاهر، پالت رنگی، سطح شیشه‌ای و کاغذ گرم، اندازه قلم وزیرمتن و تغییر آنی میان زبان فارسی و انگلیسی را تجربه نمایید.
    """.trimIndent()
}

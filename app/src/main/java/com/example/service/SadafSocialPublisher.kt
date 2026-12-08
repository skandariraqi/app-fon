package com.example.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.AdhkarData
import com.example.data.HadithData
import com.example.data.QuranData
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

enum class SocialPublishPlatform(
    val titleArabic: String,
    val candidatePackages: List<String>,
    val chooserTitle: String
) {
    TELEGRAM(
        titleArabic = "تلجرام",
        candidatePackages = listOf("org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram"),
        chooserTitle = "النشر في تلجرام"
    ),
    WHATSAPP(
        titleArabic = "واتساب",
        candidatePackages = listOf("com.whatsapp", "com.whatsapp.w4b"),
        chooserTitle = "النشر في واتساب"
    ),
    FACEBOOK(
        titleArabic = "فيسبوك",
        candidatePackages = listOf("com.facebook.katana", "com.facebook.lite"),
        chooserTitle = "النشر في فيسبوك"
    ),
    INSTAGRAM(
        titleArabic = "إنستغرام",
        candidatePackages = listOf("com.instagram.android", "com.instagram.lite"),
        chooserTitle = "النشر في إنستغرام"
    ),
    ANY(
        titleArabic = "مشاركة عامة",
        candidatePackages = emptyList(),
        chooserTitle = "مشاركة منشور سَدْف"
    )
}

enum class QuickPostTemplateType(val labelArabic: String) {
    AYAH_TAFSIR("آية وتفسير"),
    SUNNAH("سُنة مهجورة"),
    DHIKR("ذكر ودعاء"),
    HADITH("حديث وفائدة"),
    CUSTOM("منشور مخصص")
}

data class QuickSocialPostDraft(
    val templateType: QuickPostTemplateType,
    val cardText: String,
    val sourceLabel: String,
    val extraCaption: String,
    val hashtags: String = "#سدف #القرآن_الكريم #تلاوة #تدبر #أذكار"
)

/**
 * Zero-permission, offline-ready Quick Social Publishing helper for «سَدْف».
 * Renders 1080x1350 PNG cards via SadafCardImageRenderer and launches direct
 * targeted share intents to Telegram, WhatsApp (incl. Channels), and Facebook,
 * with automatic fallback to Android's system chooser and clipboard copy.
 */
object SadafSocialPublisher {

    fun generateDraft(
        type: QuickPostTemplateType,
        random: Random = Random.Default
    ): QuickSocialPostDraft {
        return when (type) {
            QuickPostTemplateType.AYAH_TAFSIR -> {
                val surah = QuranData.surahs[random.nextInt(QuranData.surahs.size)]
                val ayat = QuranData.getAyatForSurah(surah.id)
                val ayah = ayat[random.nextInt(ayat.size)]
                QuickSocialPostDraft(
                    templateType = type,
                    cardText = "﴿ ${ayah.text} ﴾",
                    sourceLabel = "سورة ${surah.nameArabic} • الآية ${ayah.number}",
                    extraCaption = "التفسير الميسر:\n${ayah.tafseer}",
                    hashtags = "#سدف #آية_وتفسير #القرآن_الكريم #سورة_${surah.nameArabic.replace(" ", "_")}"
                )
            }
            QuickPostTemplateType.SUNNAH -> {
                val sunnahs = HadithData.dailySunnahs
                val item = sunnahs[random.nextInt(sunnahs.size)]
                QuickSocialPostDraft(
                    templateType = type,
                    cardText = "${item.title}\n\n${item.description}",
                    sourceLabel = "سُنة نبوية مهجورة • ${item.hadithProof}",
                    extraCaption = "الفضل والأجر:\n${item.reward}",
                    hashtags = "#سدف #سنن_مهجورة #السنة_النبوية #حديث"
                )
            }
            QuickPostTemplateType.DHIKR -> {
                val adhkar = AdhkarData.allDhikrs
                val item = adhkar[random.nextInt(adhkar.size)]
                QuickSocialPostDraft(
                    templateType = type,
                    cardText = item.text,
                    sourceLabel = "${item.category.title} • ${item.reference}",
                    extraCaption = if (item.virtue.isNotBlank()) "الفضل والأجر:\n${item.virtue}" else "",
                    hashtags = "#سدف #أذكار #حصن_المسلم #ذكر_الله"
                )
            }
            QuickPostTemplateType.HADITH -> {
                val hadiths = HadithData.nawawiHadiths
                val item = hadiths[random.nextInt(hadiths.size)]
                QuickSocialPostDraft(
                    templateType = type,
                    cardText = item.arabicText,
                    sourceLabel = "${item.title} • ${item.source}",
                    extraCaption = "من فوائد الحديث:\n${item.explanation}",
                    hashtags = "#سدف #حديث_شريف #الأربعون_النووية #علم_شرعي"
                )
            }
            QuickPostTemplateType.CUSTOM -> {
                QuickSocialPostDraft(
                    templateType = type,
                    cardText = "اللهم اجعل القرآن العظيم ربيع قلوبنا، ونور صدورنا، وجلاء أحزاننا، وذهاب همومنا.",
                    sourceLabel = "تطبيق سَدْف • رفيقك الإسلامي اليومي",
                    extraCaption = "حمّل تطبيق سَدْف لقراءة مصحف المدينة والتفسير الميسر والأذكار ومواقيت الصلاة دون إعلانات.",
                    hashtags = "#سدف #قرآن #أذكار #صدقة_جارية"
                )
            }
        }
    }

    fun formatPostText(
        cardText: String,
        sourceLabel: String,
        extraCaption: String = "",
        hashtags: String = "",
        channelsFooter: String = ""
    ): String {
        return buildString {
            appendLine("﷽")
            appendLine()
            appendLine(cardText.trim())
            if (sourceLabel.isNotBlank()) {
                appendLine()
                appendLine("— ${sourceLabel.trim()}")
            }
            if (extraCaption.isNotBlank()) {
                appendLine()
                appendLine(extraCaption.trim())
            }
            appendLine()
            appendLine("🕊️ عبر تطبيق «سَدْف» — قرآنٌ وتفسيرٌ وذكرٌ دون إعلانات")
            if (channelsFooter.isNotBlank()) {
                appendLine()
                appendLine(channelsFooter.trim())
            }
            if (hashtags.isNotBlank()) {
                appendLine(hashtags.trim())
            }
        }.trim()
    }

    fun copyFormattedPost(
        context: Context,
        cardText: String,
        sourceLabel: String,
        extraCaption: String = "",
        hashtags: String = "",
        channelsFooter: String = ""
    ) {
        val text = formatPostText(cardText, sourceLabel, extraCaption, hashtags, channelsFooter)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("منشور سَدْف", text))
        Toast.makeText(context, "تم نسخ المنشور المنسّق جاهزاً للصق ✓", Toast.LENGTH_SHORT).show()
    }

    /**
     * Safely validates and opens an official social media channel link (Telegram, WhatsApp,
     * Facebook, Instagram, YouTube, TikTok, X, or custom HTTPS website).
     */
    fun openSocialChannelUrl(
        context: Context,
        rawUrl: String,
        platformTitle: String
    ): Boolean {
        val safeUrl = SadafAdminRepository.sanitizeHttpsUrl(rawUrl)
        if (safeUrl == null) {
            Toast.makeText(context, "رابط $platformTitle غير صالح؛ يجب أن يبدأ بـ https://", Toast.LENGTH_SHORT).show()
            return false
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            Toast.makeText(context, "تعذر فتح رابط $platformTitle على هذا الجهاز", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun publishToPlatform(
        context: Context,
        platform: SocialPublishPlatform,
        cardText: String,
        sourceLabel: String,
        extraCaption: String = "",
        hashtags: String = "",
        channelsFooter: String = "",
        authorFooter: String = "",
        theme: SadafCardVisualTheme = SadafCardVisualTheme.EMERALD,
        includeCardImage: Boolean = true
    ): Boolean {
        val formattedText = formatPostText(cardText, sourceLabel, extraCaption, hashtags, channelsFooter)

        // Facebook & Instagram ignore EXTRA_TEXT with images, so copy caption to clipboard automatically
        val needsClipboardAutoCopy = (platform == SocialPublishPlatform.FACEBOOK || platform == SocialPublishPlatform.INSTAGRAM) && includeCardImage
        if (needsClipboardAutoCopy) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("نص منشور سَدْف", formattedText))
        }

        val targetPackage = findInstalledPackage(context, platform.candidatePackages)

        return try {
            val intent = if (includeCardImage) {
                val bitmap = SadafCardImageRenderer.renderCardBitmap(
                    context = context,
                    mainText = cardText,
                    sourceLabel = sourceLabel,
                    authorFooter = authorFooter,
                    theme = theme
                )
                val cacheDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
                cacheDir.listFiles()?.forEach { old ->
                    if (System.currentTimeMillis() - old.lastModified() > 3_600_000L) old.delete()
                }
                val outFile = File(cacheDir, "sadaf_post_${System.currentTimeMillis()}.png")
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 96, fos)
                    fos.flush()
                }
                bitmap.recycle()

                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, formattedText)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, formattedText)
                }
            }

            if (targetPackage != null) {
                intent.setPackage(targetPackage)
                if (needsClipboardAutoCopy) {
                    Toast.makeText(
                        context,
                        "تم نسخ نص المنشور تلقائياً للصقه مع الصورة في ${platform.titleArabic} ✓",
                        Toast.LENGTH_LONG
                    ).show()
                }
                context.startActivity(intent)
            } else {
                if (platform != SocialPublishPlatform.ANY) {
                    Toast.makeText(
                        context,
                        "تطبيق ${platform.titleArabic} غير مثبت؛ تم فتح قائمة المشاركة العامة",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                context.startActivity(Intent.createChooser(intent, platform.chooserTitle))
            }
            true
        } catch (_: Exception) {
            Toast.makeText(context, "تعذر فتح تطبيق المشاركة حالياً", Toast.LENGTH_SHORT).show()
            false
        }
    }

    private fun findInstalledPackage(context: Context, candidates: List<String>): String? {
        if (candidates.isEmpty()) return null
        val pm = context.packageManager
        for (pkg in candidates) {
            val installed = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
            if (installed) return pkg
        }
        return null
    }
}

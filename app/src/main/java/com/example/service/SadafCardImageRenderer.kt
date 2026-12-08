package com.example.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.io.File
import java.io.FileOutputStream

enum class SadafCardVisualTheme(
    val id: String,
    val titleArabic: String,
    val topColor: Int,
    val bottomColor: Int,
    val textColor: Int,
    val accentColor: Int,
    val borderColor: Int
) {
    EMERALD(
        id = "emerald",
        titleArabic = "زمرد سَدْف",
        topColor = Color.parseColor("#0B3B28"),
        bottomColor = Color.parseColor("#051F15"),
        textColor = Color.parseColor("#F5FDF8"),
        accentColor = Color.parseColor("#F4D078"),
        borderColor = Color.parseColor("#C9A227")
    ),
    GOLD(
        id = "gold",
        titleArabic = "ذهب الأندلس",
        topColor = Color.parseColor("#FEF6DC"),
        bottomColor = Color.parseColor("#F5DF9F"),
        textColor = Color.parseColor("#3B1B05"),
        accentColor = Color.parseColor("#9A5B0B"),
        borderColor = Color.parseColor("#C28418")
    ),
    MIDNIGHT(
        id = "midnight",
        titleArabic = "سدف الفجر",
        topColor = Color.parseColor("#0E2238"),
        bottomColor = Color.parseColor("#1D4450"),
        textColor = Color.parseColor("#F8FAFC"),
        accentColor = Color.parseColor("#FDE68A"),
        borderColor = Color.parseColor("#D4AF37")
    ),
    PARCHMENT(
        id = "parchment",
        titleArabic = "رقّ العاج",
        topColor = Color.parseColor("#FBF7EC"),
        bottomColor = Color.parseColor("#EFE2C6"),
        textColor = Color.parseColor("#1E1B18"),
        accentColor = Color.parseColor("#0F5132"),
        borderColor = Color.parseColor("#B58931")
    ),
    ROYAL_TEAL(
        id = "royal_teal",
        titleArabic = "فيروز النبوي",
        topColor = Color.parseColor("#0A3A40"),
        bottomColor = Color.parseColor("#061E24"),
        textColor = Color.parseColor("#F0FDFA"),
        accentColor = Color.parseColor("#5EEAD4"),
        borderColor = Color.parseColor("#D4AF37")
    ),
    ROSE_DAWN(
        id = "rose_dawn",
        titleArabic = "شفق المدينة",
        topColor = Color.parseColor("#3B1C32"),
        bottomColor = Color.parseColor("#1A0B18"),
        textColor = Color.parseColor("#FFF7ED"),
        accentColor = Color.parseColor("#FCD34D"),
        borderColor = Color.parseColor("#E5B567")
    );

    companion object {
        fun fromId(id: String): SadafCardVisualTheme = entries.find { it.id == id } ?: EMERALD
    }
}

/**
 * Renders high-resolution (1080x1350) styled Islamic Tadabbur & Dawah artwork cards
 * signed with «سَدْف» into app cache and shares via FileProvider (zero storage permissions).
 */
object SadafCardImageRenderer {

    fun renderCardBitmap(
        context: Context,
        mainText: String,
        sourceLabel: String,
        authorFooter: String = "",
        theme: SadafCardVisualTheme = SadafCardVisualTheme.EMERALD
    ): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                theme.topColor, theme.bottomColor,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Subtle ornamental double frame + geometric corner diamonds
        val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = theme.borderColor
            strokeWidth = 6f
        }
        val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = theme.borderColor
            alpha = 140
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(RectF(44f, 44f, width - 44f, height - 44f), 40f, 40f, outerBorderPaint)
        canvas.drawRoundRect(RectF(66f, 66f, width - 66f, height - 66f), 30f, 30f, innerBorderPaint)

        val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = theme.borderColor
            alpha = 200
        }
        val corners = listOf(88f to 88f, (width - 88f) to 88f, 88f to (height - 88f), (width - 88f) to (height - 88f))
        corners.forEach { (cx, cy) ->
            canvas.save()
            canvas.rotate(45f, cx, cy)
            canvas.drawRect(cx - 10f, cy - 10f, cx + 10f, cy + 10f, cornerPaint)
            canvas.restore()
        }

        // Load bundled Amiri & Cairo fonts from res/font/, with Serif fallback
        val amiriBase = try {
            ResourcesCompat.getFont(context, R.font.amiri)
        } catch (_: Exception) {
            Typeface.SERIF
        } ?: Typeface.SERIF
        val amiriTypeface = Typeface.create(amiriBase, Typeface.BOLD)

        val regularTypeface = try {
            ResourcesCompat.getFont(context, R.font.cairo)
        } catch (_: Exception) {
            amiriBase
        } ?: amiriBase

        // 3. Header ornament + Bismillah
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentColor
            textSize = 46f
            typeface = amiriTypeface
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("❖  بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ  ❖", width / 2f, 185f, headerPaint)

        // Decorative divider line under header
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.borderColor
            alpha = 170
            strokeWidth = 3f
        }
        canvas.drawLine(280f, 225f, width - 280f, 225f, divPaint)

        // 4. Main centered multi-line text (auto-sizes cleanly based on length)
        val trimmed = mainText.trim().ifBlank { "﴿أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ﴾" }
        val dynamicTextSize = when {
            trimmed.length <= 70 -> 62f
            trimmed.length <= 140 -> 52f
            trimmed.length <= 240 -> 44f
            else -> 36f
        }
        val bodyTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textColor
            textSize = dynamicTextSize
            typeface = amiriTypeface
        }
        val contentWidth = width - 210
        val staticLayout = StaticLayout.Builder
            .obtain(trimmed, 0, trimmed.length, bodyTextPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(14f, 1.15f)
            .setIncludePad(true)
            .build()

        val textAreaTop = 270f
        val textAreaBottom = 990f
        val availableH = textAreaBottom - textAreaTop
        val startY = textAreaTop + ((availableH - staticLayout.height) / 2f).coerceAtLeast(0f)

        canvas.save()
        canvas.translate((width - contentWidth) / 2f, startY)
        staticLayout.draw(canvas)
        canvas.restore()

        // 5. Source pill
        if (sourceLabel.isNotBlank()) {
            val sourcePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.accentColor
                textSize = 36f
                typeface = amiriTypeface
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("— ${sourceLabel.trim()} —", width / 2f, 1085f, sourcePaint)
        }

        // 6. Optional sender / author line
        if (authorFooter.isNotBlank()) {
            val authorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.textColor
                alpha = 200
                textSize = 30f
                typeface = regularTypeface
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(authorFooter.trim(), width / 2f, 1145f, authorPaint)
        }

        // 7. Luxury «سَدْف» signature footer
        canvas.drawLine(340f, 1185f, width - 340f, 1185f, divPaint)
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentColor
            textSize = 40f
            typeface = amiriTypeface
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("تطبيق سَدْف  •  نورٌ وتدبر", width / 2f, 1245f, brandPaint)

        return bitmap
    }

    fun shareCardAsImage(
        context: Context,
        mainText: String,
        sourceLabel: String,
        authorFooter: String = "",
        theme: SadafCardVisualTheme = SadafCardVisualTheme.EMERALD
    ): Boolean {
        return try {
            val bitmap = renderCardBitmap(context, mainText, sourceLabel, authorFooter, theme)
            val cacheDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            // Keep cache tidy (delete old rendered cards)
            cacheDir.listFiles()?.forEach { old ->
                if (System.currentTimeMillis() - old.lastModified() > 3_600_000L) old.delete()
            }
            val outFile = File(cacheDir, "sadaf_card_${System.currentTimeMillis()}.png")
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
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "بطاقة تدبر من تطبيق سَدْف")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "مشاركة بطاقة سَدْف المصورة"))
            true
        } catch (_: Exception) {
            false
        }
    }
}

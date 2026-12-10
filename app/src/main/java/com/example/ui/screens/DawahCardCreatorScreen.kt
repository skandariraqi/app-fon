package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenDark
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

data class CardThemeStyle(
    val id: String,
    val name: String,
    val backgroundBrush: Brush,
    val textColor: Color,
    val accentColor: Color,
    val borderColor: Color,
    val surfaceColor: Color
)

object CardThemes {
    val emerald = CardThemeStyle(
        id = "emerald",
        name = "الزمرد الإسلامي",
        backgroundBrush = Brush.verticalGradient(listOf(Color(0xFF064E3B), Color(0xFF022C22))),
        textColor = Color(0xFFF0FDF4),
        accentColor = Color(0xFFFBBF24),
        borderColor = Color(0xFFD97706),
        surfaceColor = Color(0xFF064E3B).copy(alpha = 0.6f)
    )

    val royalGold = CardThemeStyle(
        id = "gold",
        name = "الذهب الملكي",
        backgroundBrush = Brush.verticalGradient(listOf(Color(0xFFFEF3C7), Color(0xFFFDE68A))),
        textColor = Color(0xFF451A03),
        accentColor = Color(0xFFB45309),
        borderColor = Color(0xFFD97706),
        surfaceColor = Color(0xFFFFFBEB)
    )

    val midnight = CardThemeStyle(
        id = "midnight",
        name = "سكينة الليل",
        backgroundBrush = Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B))),
        textColor = Color(0xFFF8FAFC),
        accentColor = Color(0xFF38BDF8),
        borderColor = Color(0xFF0284C7),
        surfaceColor = Color(0xFF1E293B).copy(alpha = 0.7f)
    )

    val parchment = CardThemeStyle(
        id = "parchment",
        name = "ورق عتيق",
        backgroundBrush = Brush.verticalGradient(listOf(Color(0xFFFBF7EC), Color(0xFFF0E5D0))),
        textColor = Color(0xFF1C1917),
        accentColor = Color(0xFF854D0E),
        borderColor = Color(0xFFA16207),
        surfaceColor = Color(0xFFFDFBF7)
    )

    val allThemes = listOf(emerald, royalGold, midnight, parchment)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DawahCardCreatorScreen(
    initialText: String? = null,
    initialSource: String? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val presetSnippets = listOf(
        Pair("وَمَا تَوْفِيقِي إِلَّا بِاللَّهِ عَلَيْهِ تَوَكَّلْتُ وَإِلَيْهِ أُنِيبُ", "سورة هود: 88"),
        Pair("أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ", "سورة الرعد: 28"),
        Pair("فَإِنَّ مَعَ الْعُسْرِ يُسْرًا • إِنَّ مَعَ الْعُسْرِ يُسْرًا", "سورة الشرح: 5-6"),
        Pair("كَلِمَتَانِ خَفِيفَتَانِ عَلَى اللِّسَانِ، ثَقِيلَتَانِ فِي الْمِيزَانِ، حَبِيبَتَانِ إِلَى الرَّحْمَنِ: سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ", "حديث صحيح"),
        Pair("احْفَظِ اللَّهَ يَحْفَظْكَ، احْفَظِ اللَّهَ تَجِدْهُ تُجَاهَكَ", "حديث صحيح"),
        Pair("مَنْ لَزِمَ الِاسْتِغْفَارَ جَعَلَ اللَّهُ لَهُ مِنْ كُلِّ هَمٍّ فَرَجًا، وَمِنْ كُلِّ ضِيقٍ مَخْرَجًا، وَرَزَقَهُ مِنْ حَيْثُ لَا يَحْتَسِبُ", "حديث مأثور")
    )

    var cardText by remember(initialText) { mutableStateOf(initialText?.takeIf { it.isNotBlank() } ?: presetSnippets.first().first) }
    var cardSource by remember(initialSource) { mutableStateOf(initialSource?.takeIf { it.isNotBlank() } ?: presetSnippets.first().second) }
    var senderName by remember { mutableStateOf("محب الخير لكم") }
    var selectedTheme by remember { mutableStateOf(CardThemes.emerald) }

    fun buildShareableText(): String {
        return """
            ﷽
            
            « $cardText »
            
            📖 المصدر: $cardSource
            
            ✍️ الإهداء: $senderName
            🕊️ تم الإنشاء بواسطة تطبيق: سَدْف
        """.trimIndent()
    }

    fun shareCard() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, buildShareableText())
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة البطاقة الدعوية"))
    }

    fun copyCard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Dawah Card", buildShareableText())
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "تم نسخ محتوى البطاقة الدعوية بنجاح 📋", Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "مُصمم البطاقات الدعوية",
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("card_creator_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(onClick = { shareCard() }) {
                        Icon(Icons.Filled.Share, contentDescription = "مشاركة", tint = IslamicGreenPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))

                // Live Card Preview
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 260.dp),
                    shape = RoundedCornerShape(22.dp),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(selectedTheme.borderColor))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(selectedTheme.backgroundBrush)
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, selectedTheme.borderColor.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                .padding(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                // Decorative Bismillah Header
                                Text(
                                    text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = selectedTheme.accentColor,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                // Main Text Body
                                Text(
                                    text = "« $cardText »",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 20.sp,
                                    lineHeight = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = selectedTheme.textColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                // Source Badge
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = selectedTheme.surfaceColor
                                ) {
                                    Text(
                                        text = cardSource,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = selectedTheme.accentColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Sender signature
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "سَدْف",
                                        fontSize = 10.sp,
                                        color = selectedTheme.textColor.copy(alpha = 0.6f)
                                    )
                                    Text(
                                        text = "إهداء: $senderName",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = selectedTheme.textColor.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Theme Selector Chips
            item {
                Text(
                    text = "اختر نمط ولون البطاقة:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(CardThemes.allThemes) { theme ->
                        val isSelected = selectedTheme.id == theme.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedTheme = theme },
                            label = { Text(theme.name, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(theme.accentColor)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IslamicGreenPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            // Preset Verses & Hadiths Chips
            item {
                Text(
                    text = "اختر من الآيات والأحاديث المأثورة:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(presetSnippets) { (text, source) ->
                        val isSelected = cardText == text
                        SuggestionChip(
                            onClick = {
                                cardText = text
                                cardSource = source
                            },
                            label = {
                                Text(
                                    text = source,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = if (isSelected) IslamicGreenLight else MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    }
                }
            }

            // Custom Text Input
            item {
                Text(
                    text = "أو اكتب نص التذكرة الدعوية بنفسك:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = cardText,
                    onValueChange = { cardText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    placeholder = { Text("اكتب آية أو حديثاً أو نصيحة أخوية...") }
                )
            }

            // Sender Name Field
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = cardSource,
                        onValueChange = { cardSource = it },
                        label = { Text("المصدر") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = senderName,
                        onValueChange = { senderName = it },
                        label = { Text("اسم المرسل / الإهداء") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // Action Buttons Column: High-Res PNG Image Share + Text Share / Copy
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val ok = com.example.service.SadafCardImageRenderer.shareCardAsImage(
                                context = context,
                                mainText = cardText,
                                sourceLabel = cardSource,
                                authorFooter = senderName,
                                theme = com.example.service.SadafCardVisualTheme.fromId(selectedTheme.id)
                            )
                            if (!ok) {
                                Toast.makeText(context, "تعذر تصدير الصورة حالياً", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("share_card_image_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("مشاركة كبطاقة مصوّرة عالية الدقة (PNG)", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }

                    // 1-Tap Direct Social Publishing 2x2 Grid (Telegram, WhatsApp, Facebook, Instagram)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    com.example.service.SadafSocialPublisher.publishToPlatform(
                                        context = context,
                                        platform = com.example.service.SocialPublishPlatform.TELEGRAM,
                                        cardText = cardText,
                                        sourceLabel = cardSource,
                                        authorFooter = senderName,
                                        theme = com.example.service.SadafCardVisualTheme.fromId(selectedTheme.id),
                                        includeCardImage = true
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0088CC)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("card_share_telegram_btn")
                            ) {
                                Text("تلجرام", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1)
                            }

                            Button(
                                onClick = {
                                    com.example.service.SadafSocialPublisher.publishToPlatform(
                                        context = context,
                                        platform = com.example.service.SocialPublishPlatform.WHATSAPP,
                                        cardText = cardText,
                                        sourceLabel = cardSource,
                                        authorFooter = senderName,
                                        theme = com.example.service.SadafCardVisualTheme.fromId(selectedTheme.id),
                                        includeCardImage = true
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FAF52)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("card_share_whatsapp_btn")
                            ) {
                                Text("واتساب", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    com.example.service.SadafSocialPublisher.publishToPlatform(
                                        context = context,
                                        platform = com.example.service.SocialPublishPlatform.FACEBOOK,
                                        cardText = cardText,
                                        sourceLabel = cardSource,
                                        authorFooter = senderName,
                                        theme = com.example.service.SadafCardVisualTheme.fromId(selectedTheme.id),
                                        includeCardImage = true
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1877F2)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("card_share_facebook_btn")
                            ) {
                                Text("فيسبوك", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF))
                                        )
                                    )
                                    .clickable {
                                        com.example.service.SadafSocialPublisher.publishToPlatform(
                                            context = context,
                                            platform = com.example.service.SocialPublishPlatform.INSTAGRAM,
                                            cardText = cardText,
                                            sourceLabel = cardSource,
                                            authorFooter = senderName,
                                            theme = com.example.service.SadafCardVisualTheme.fromId(selectedTheme.id),
                                            includeCardImage = true
                                        )
                                    }
                                    .testTag("card_share_instagram_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "إنستغرام",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { shareCard() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_card_btn"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("مشاركة نصية", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, softWrap = false)
                        }

                        OutlinedButton(
                            onClick = { copyCard() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_card_btn"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("نسخ النص", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.QuickPostTemplateType
import com.example.service.SadafCardVisualTheme
import com.example.service.SadafSocialChannelsConfig
import com.example.service.SadafSocialPublisher
import com.example.service.SocialPublishPlatform
import com.example.ui.components.OfficialSocialChannelsCard
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

/**
 * In-app Official Channels Manager & Quick Social Publisher Studio for «سَدْف» Admin Console:
 * 1) Configure & live-sync all official channel links (Telegram, WhatsApp, Facebook, Instagram,
 *    YouTube, TikTok, X, and Custom Website/Platform) directly to Firestore + offline cache.
 * 2) 1-tap offline post generator with live 6-theme PNG card preview and direct publish buttons
 *    for Telegram, WhatsApp, Facebook, and Instagram, plus optional channel links footer.
 */
@Composable
fun AdminSocialPublisherTab(
    liveSocialChannels: SadafSocialChannelsConfig,
    onSaveSocialChannels: (SadafSocialChannelsConfig) -> Unit
) {
    val context = LocalContext.current

    // 0 = Official Channels Links Manager, 1 = Quick Social Publisher Studio
    var activeSubMode by remember { mutableIntStateOf(0) }

    // Editable Social Channels State (keyed on content fields so server timestamp ticks don't reset typing)
    val channelsContentKey = remember(
        liveSocialChannels.telegramUrl,
        liveSocialChannels.whatsappUrl,
        liveSocialChannels.facebookUrl,
        liveSocialChannels.instagramUrl,
        liveSocialChannels.youtubeUrl,
        liveSocialChannels.tiktokUrl,
        liveSocialChannels.xUrl,
        liveSocialChannels.customLabel,
        liveSocialChannels.customUrl
    ) {
        listOf(
            liveSocialChannels.telegramUrl,
            liveSocialChannels.whatsappUrl,
            liveSocialChannels.facebookUrl,
            liveSocialChannels.instagramUrl,
            liveSocialChannels.youtubeUrl,
            liveSocialChannels.tiktokUrl,
            liveSocialChannels.xUrl,
            liveSocialChannels.customLabel,
            liveSocialChannels.customUrl
        )
    }
    var telegramUrl by remember(channelsContentKey) { mutableStateOf(liveSocialChannels.telegramUrl) }
    var whatsappUrl by remember(channelsContentKey) { mutableStateOf(liveSocialChannels.whatsappUrl) }
    var facebookUrl by remember(channelsContentKey) { mutableStateOf(liveSocialChannels.facebookUrl) }
    var instagramUrl by remember(channelsContentKey) { mutableStateOf(liveSocialChannels.instagramUrl) }
    var youtubeUrl by remember(channelsContentKey) { mutableStateOf(liveSocialChannels.youtubeUrl) }
    var tiktokUrl by remember(channelsContentKey) { mutableStateOf(liveSocialChannels.tiktokUrl) }
    var xUrl by remember(channelsContentKey) { mutableStateOf(liveSocialChannels.xUrl) }
    var customLabel by remember(channelsContentKey) { mutableStateOf(liveSocialChannels.customLabel) }
    var customUrl by remember(channelsContentKey) { mutableStateOf(liveSocialChannels.customUrl) }

    val draftChannelsConfig = remember(
        telegramUrl, whatsappUrl, facebookUrl, instagramUrl,
        youtubeUrl, tiktokUrl, xUrl, customLabel, customUrl
    ) {
        SadafSocialChannelsConfig(
            telegramUrl = telegramUrl,
            whatsappUrl = whatsappUrl,
            facebookUrl = facebookUrl,
            instagramUrl = instagramUrl,
            youtubeUrl = youtubeUrl,
            tiktokUrl = tiktokUrl,
            xUrl = xUrl,
            customLabel = customLabel,
            customUrl = customUrl
        )
    }

    // Quick Social Publisher State
    var selectedType by remember { mutableStateOf(QuickPostTemplateType.AYAH_TAFSIR) }
    var draft by remember { mutableStateOf(SadafSocialPublisher.generateDraft(QuickPostTemplateType.AYAH_TAFSIR)) }
    var cardText by remember { mutableStateOf(draft.cardText) }
    var sourceLabel by remember { mutableStateOf(draft.sourceLabel) }
    var extraCaption by remember { mutableStateOf(draft.extraCaption) }
    var hashtags by remember { mutableStateOf(draft.hashtags) }
    var selectedTheme by remember { mutableStateOf(SadafCardVisualTheme.EMERALD) }
    var includeCardImage by remember { mutableStateOf(true) }
    var appendChannelLinks by remember { mutableStateOf(true) }

    fun loadTemplate(type: QuickPostTemplateType) {
        selectedType = type
        val generated = SadafSocialPublisher.generateDraft(type)
        draft = generated
        cardText = generated.cardText
        sourceLabel = generated.sourceLabel
        extraCaption = generated.extraCaption
        hashtags = generated.hashtags
    }

    val activeFooter = remember(appendChannelLinks, liveSocialChannels) {
        if (appendChannelLinks) liveSocialChannels.buildPostLinksFooter() else ""
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("admin_social_publisher_tab"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        // Mode Switcher Pills: Official Channels vs Quick Publisher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val channelsSelected = activeSubMode == 0
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (channelsSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (channelsSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable { activeSubMode = 0 }
                        .testTag("social_mode_channels_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Link,
                            contentDescription = null,
                            tint = if (channelsSelected) Color.White else IslamicGreenPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "روابط قنواتي (${liveSocialChannels.activeChannels().size})",
                            color = if (channelsSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }

                val publisherSelected = activeSubMode == 1
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (publisherSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (publisherSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable { activeSubMode = 1 }
                        .testTag("social_mode_publisher_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = if (publisherSelected) Color.White else IslamicGreenPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "النشر السريع",
                            color = if (publisherSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (activeSubMode == 0) {
            // ================= MODE 0: OFFICIAL SOCIAL CHANNELS MANAGER =================
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = IslamicGreenLight,
                    border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = IslamicGreenPrimary,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Public, contentDescription = null, tint = Color.White)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "روابط قنوات وحسابات سَدْف الرسمية",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = IslamicGreenPrimary
                            )
                            Text(
                                text = "أضف روابط قنواتك (تلجرام، واتساب، فيسبوك، إنستغرام، يوتيوب، تيك توك، منصة X أو موقعك) لتظهر كأزرار أنيقة للمستخدمين في الرئيسية والإعدادات فوراً.",
                                fontSize = 11.5.sp,
                                lineHeight = 17.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Live Preview of Channel Buttons as Users See Them
            if (draftChannelsConfig.activeChannels().isNotEmpty()) {
                item {
                    OfficialSocialChannelsCard(
                        config = draftChannelsConfig,
                        title = "معاينة الأزرار كما ستظهر للمستخدمين",
                        subtitle = "اضغط على أي زر لتجربة فتح القناة مباشرة"
                    )
                }
            }

            // Channel URL Inputs Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "أدخل روابط قنواتك (اترك أي خانة فارغة لإخفاء زرها):",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = IslamicGreenPrimary
                        )
                        Text(
                            text = "تُقبل الروابط مع https:// أو بدونها (مثل: t.me/channel) وسيتم تأمينها وتفعيلها تلقائياً.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        ChannelUrlInputField(
                            label = "رابط قناة تلجرام (Telegram)",
                            placeholder = "https://t.me/your_channel",
                            value = telegramUrl,
                            onValueChange = { telegramUrl = it },
                            platformTitle = "تلجرام",
                            testTagName = "admin_channel_telegram_input"
                        )
                        ChannelUrlInputField(
                            label = "رابط قناة واتساب (WhatsApp)",
                            placeholder = "https://whatsapp.com/channel/...",
                            value = whatsappUrl,
                            onValueChange = { whatsappUrl = it },
                            platformTitle = "واتساب",
                            testTagName = "admin_channel_whatsapp_input"
                        )
                        ChannelUrlInputField(
                            label = "رابط صفحة فيسبوك (Facebook)",
                            placeholder = "https://facebook.com/yourpage",
                            value = facebookUrl,
                            onValueChange = { facebookUrl = it },
                            platformTitle = "فيسبوك",
                            testTagName = "admin_channel_facebook_input"
                        )
                        ChannelUrlInputField(
                            label = "رابط حساب إنستغرام (Instagram)",
                            placeholder = "https://instagram.com/yourhandle",
                            value = instagramUrl,
                            onValueChange = { instagramUrl = it },
                            platformTitle = "إنستغرام",
                            testTagName = "admin_channel_instagram_input"
                        )
                        ChannelUrlInputField(
                            label = "رابط قناة يوتيوب (YouTube)",
                            placeholder = "https://youtube.com/@yourchannel",
                            value = youtubeUrl,
                            onValueChange = { youtubeUrl = it },
                            platformTitle = "يوتيوب",
                            testTagName = "admin_channel_youtube_input"
                        )
                        ChannelUrlInputField(
                            label = "رابط حساب تيك توك (TikTok)",
                            placeholder = "https://tiktok.com/@yourhandle",
                            value = tiktokUrl,
                            onValueChange = { tiktokUrl = it },
                            platformTitle = "تيك توك",
                            testTagName = "admin_channel_tiktok_input"
                        )
                        ChannelUrlInputField(
                            label = "رابط منصة إكس (X / Twitter)",
                            placeholder = "https://x.com/yourhandle",
                            value = xUrl,
                            onValueChange = { xUrl = it },
                            platformTitle = "منصة X",
                            testTagName = "admin_channel_x_input"
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        OutlinedTextField(
                            value = customLabel,
                            onValueChange = { customLabel = it },
                            label = { Text("اسم الرابط الإضافي (مثل: ثريدز / سناب شات / موقعنا)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_channel_custom_label_input")
                        )
                        ChannelUrlInputField(
                            label = "الرابط الإضافي (https://...)",
                            placeholder = "https://example.com",
                            value = customUrl,
                            onValueChange = { customUrl = it },
                            platformTitle = customLabel.ifBlank { "الرابط الإضافي" },
                            testTagName = "admin_channel_custom_url_input"
                        )

                        Button(
                            onClick = { onSaveSocialChannels(draftChannelsConfig) },
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("admin_save_social_channels_btn")
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("حفظ وتعميم روابط القنوات فوراً", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        } else {
            // ================= MODE 1: QUICK SOCIAL PUBLISHER STUDIO =================
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = IslamicGreenLight,
                    border = BorderStroke(1.dp, IslamicGreenPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = IslamicGreenPrimary,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Campaign, contentDescription = null, tint = Color.White)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "استوديو النشر السريع لقنوات سَدْف",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = IslamicGreenPrimary
                            )
                            Text(
                                text = "جهّز بطاقة ومنشوراً جاهزاً وانشره بضغطة واحدة في تلجرام وواتساب وفيسبوك وإنستغرام.",
                                fontSize = 11.5.sp,
                                lineHeight = 17.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Template Type Selector + Shuffle Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "اختر نوع المحتوى:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    FilledTonalButton(
                        onClick = { loadTemplate(selectedType) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("social_pub_shuffle_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("اختيار جديد عشوائي", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(QuickPostTemplateType.entries) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { loadTemplate(type) },
                            label = {
                                Text(
                                    type.labelArabic,
                                    fontSize = 12.sp,
                                    fontWeight = if (selectedType == type) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("social_pub_type_${type.name.lowercase()}")
                        )
                    }
                }
            }

            // Live Visual Card Preview
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(selectedTheme.topColor), Color(selectedTheme.bottomColor))
                            )
                        )
                        .border(
                            width = 1.5.dp,
                            color = Color(selectedTheme.borderColor),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .padding(20.dp)
                        .testTag("social_pub_preview_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "﷽",
                            fontFamily = AmiriFontFamily,
                            fontSize = 18.sp,
                            color = Color(selectedTheme.accentColor)
                        )
                        Text(
                            text = cardText.ifBlank { "اكتب نص البطاقة هنا..." },
                            fontFamily = AmiriFontFamily,
                            fontSize = 18.sp,
                            lineHeight = 30.sp,
                            color = Color(selectedTheme.textColor),
                            textAlign = TextAlign.Center,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (sourceLabel.isNotBlank()) {
                            Text(
                                text = "— $sourceLabel",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(selectedTheme.accentColor),
                                textAlign = TextAlign.Center
                            )
                        }
                        HorizontalDivider(
                            color = Color(selectedTheme.borderColor).copy(alpha = 0.45f),
                            modifier = Modifier.width(120.dp)
                        )
                        Text(
                            text = "تطبيق سَدْف  •  نورٌ وتدبر",
                            fontFamily = AmiriFontFamily,
                            fontSize = 13.sp,
                            color = Color(selectedTheme.accentColor)
                        )
                    }
                }
            }

            // 6 Luxury Themes Picker
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SadafCardVisualTheme.entries) { theme ->
                        val isSelected = selectedTheme == theme
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) IslamicGreenLight else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) IslamicGreenPrimary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clickable { selectedTheme = theme }
                                .testTag("social_pub_theme_${theme.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(theme.topColor))
                                        .border(1.dp, Color(theme.borderColor), CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = theme.titleArabic,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Editable Fields
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = cardText,
                            onValueChange = { cardText = it },
                            label = { Text("نص البطاقة الرئيسي") },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = sourceLabel,
                            onValueChange = { sourceLabel = it },
                            label = { Text("المصدر / السورة") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = extraCaption,
                            onValueChange = { extraCaption = it },
                            label = { Text("الشرح / التفسير المرافق للمنشور") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = hashtags,
                            onValueChange = { hashtags = it },
                            label = { Text("الوسوم (Hashtags)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("إرفاق صورة البطاقة (PNG عالية الدقة)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(
                                    if (includeCardImage) "سيتم إرسال الصورة مع النص المنسّق" else "سيتم إرسال النص المنسّق فقط",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = includeCardImage,
                                onCheckedChange = { includeCardImage = it }
                            )
                        }
                        if (liveSocialChannels.activeChannels().isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("تذييل المنشور بروابط قنواتي", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        "إضافة روابط قنواتك (${liveSocialChannels.activeChannels().size}) تلقائياً أسفل النص",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = appendChannelLinks,
                                    onCheckedChange = { appendChannelLinks = it }
                                )
                            }
                        }
                    }
                }
            }

            // Direct 1-Tap Platform Publish Buttons (Telegram, WhatsApp, Facebook, Instagram)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "انشر الآن بضغطة واحدة:",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp,
                            color = IslamicGreenPrimary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    SadafSocialPublisher.publishToPlatform(
                                        context = context,
                                        platform = SocialPublishPlatform.TELEGRAM,
                                        cardText = cardText,
                                        sourceLabel = sourceLabel,
                                        extraCaption = extraCaption,
                                        hashtags = hashtags,
                                        channelsFooter = activeFooter,
                                        theme = selectedTheme,
                                        includeCardImage = includeCardImage
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0088CC)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("social_pub_telegram_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تلجرام", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            }

                            Button(
                                onClick = {
                                    SadafSocialPublisher.publishToPlatform(
                                        context = context,
                                        platform = SocialPublishPlatform.WHATSAPP,
                                        cardText = cardText,
                                        sourceLabel = sourceLabel,
                                        extraCaption = extraCaption,
                                        hashtags = hashtags,
                                        channelsFooter = activeFooter,
                                        theme = selectedTheme,
                                        includeCardImage = includeCardImage
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FAF52)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("social_pub_whatsapp_btn")
                            ) {
                                Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("واتساب", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    SadafSocialPublisher.publishToPlatform(
                                        context = context,
                                        platform = SocialPublishPlatform.FACEBOOK,
                                        cardText = cardText,
                                        sourceLabel = sourceLabel,
                                        extraCaption = extraCaption,
                                        hashtags = hashtags,
                                        channelsFooter = activeFooter,
                                        theme = selectedTheme,
                                        includeCardImage = includeCardImage
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1877F2)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("social_pub_facebook_btn")
                            ) {
                                Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("فيسبوك", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF))
                                        )
                                    )
                                    .clickable {
                                        SadafSocialPublisher.publishToPlatform(
                                            context = context,
                                            platform = SocialPublishPlatform.INSTAGRAM,
                                            cardText = cardText,
                                            sourceLabel = sourceLabel,
                                            extraCaption = extraCaption,
                                            hashtags = hashtags,
                                            channelsFooter = activeFooter,
                                            theme = selectedTheme,
                                            includeCardImage = includeCardImage
                                        )
                                    }
                                    .testTag("social_pub_instagram_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Filled.PhotoCamera,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        "إنستغرام",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    SadafSocialPublisher.copyFormattedPost(
                                        context = context,
                                        cardText = cardText,
                                        sourceLabel = sourceLabel,
                                        extraCaption = extraCaption,
                                        hashtags = hashtags,
                                        channelsFooter = activeFooter
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("social_pub_copy_btn")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("نسخ النص المنسّق", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            FilledTonalButton(
                                onClick = {
                                    SadafSocialPublisher.publishToPlatform(
                                        context = context,
                                        platform = SocialPublishPlatform.ANY,
                                        cardText = cardText,
                                        sourceLabel = sourceLabel,
                                        extraCaption = extraCaption,
                                        hashtags = hashtags,
                                        channelsFooter = activeFooter,
                                        theme = selectedTheme,
                                        includeCardImage = includeCardImage
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("social_pub_any_btn")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("مشاركة لأي تطبيق", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = IslamicGoldLight.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "تلميح: عند النشر كصورة على فيسبوك أو إنستغرام يتم نسخ النص المنسّق تلقائياً إلى الحافظة لتلصقه مباشرة مع الصورة.",
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelUrlInputField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    platformTitle: String,
    testTagName: String
) {
    val context = LocalContext.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.5.sp) },
        placeholder = { Text(placeholder, fontSize = 12.sp) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        trailingIcon = {
            if (value.isNotBlank()) {
                IconButton(
                    onClick = {
                        SadafSocialPublisher.openSocialChannelUrl(context, value, platformTitle)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInNew,
                        contentDescription = "تجربة فتح $platformTitle",
                        tint = IslamicGreenPrimary
                    )
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTagName)
    )
}

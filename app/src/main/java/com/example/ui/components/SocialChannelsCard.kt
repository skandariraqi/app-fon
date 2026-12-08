package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.OfficialSocialChannelType
import com.example.service.SadafSocialChannelsConfig
import com.example.service.SadafSocialPublisher
import com.example.service.SocialChannelLinkItem
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

private data class ChannelBrandStyle(
    val icon: ImageVector,
    val gradientColors: List<Color>,
    val contentColor: Color = Color.White
)

private fun brandStyleFor(type: OfficialSocialChannelType): ChannelBrandStyle = when (type) {
    OfficialSocialChannelType.TELEGRAM -> ChannelBrandStyle(
        icon = Icons.AutoMirrored.Filled.Send,
        gradientColors = listOf(Color(0xFF0088CC), Color(0xFF006CA3))
    )
    OfficialSocialChannelType.WHATSAPP -> ChannelBrandStyle(
        icon = Icons.Filled.Chat,
        gradientColors = listOf(Color(0xFF25D366), Color(0xFF128C7E))
    )
    OfficialSocialChannelType.FACEBOOK -> ChannelBrandStyle(
        icon = Icons.Filled.Public,
        gradientColors = listOf(Color(0xFF1877F2), Color(0xFF145DBF))
    )
    OfficialSocialChannelType.INSTAGRAM -> ChannelBrandStyle(
        icon = Icons.Filled.PhotoCamera,
        gradientColors = listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF))
    )
    OfficialSocialChannelType.YOUTUBE -> ChannelBrandStyle(
        icon = Icons.Filled.PlayCircle,
        gradientColors = listOf(Color(0xFFFF0000), Color(0xFFCC0000))
    )
    OfficialSocialChannelType.TIKTOK -> ChannelBrandStyle(
        icon = Icons.Filled.MusicNote,
        gradientColors = listOf(Color(0xFF111827), Color(0xFF27272A))
    )
    OfficialSocialChannelType.X_TWITTER -> ChannelBrandStyle(
        icon = Icons.Filled.AlternateEmail,
        gradientColors = listOf(Color(0xFF0F172A), Color(0xFF334155))
    )
    OfficialSocialChannelType.CUSTOM -> ChannelBrandStyle(
        icon = Icons.Filled.Language,
        gradientColors = listOf(Color(0xFF0F766E), Color(0xFF065F46))
    )
}

/**
 * Reusable branded card showing the owner's configured official channels
 * (Telegram, WhatsApp, Facebook, Instagram, YouTube, TikTok, X, and Custom Link).
 *
 * - Only renders buttons for channels that have a valid HTTPS link configured (no dead-end buttons).
 * - If [showAdminSetupWhenEmpty] is true and no channels are configured yet, renders a direct
 *   1-tap setup CTA for the app admin to paste their channel URLs.
 */
@Composable
fun OfficialSocialChannelsCard(
    config: SadafSocialChannelsConfig,
    modifier: Modifier = Modifier,
    title: String = "قنوات وحسابات سَدْف الرسمية",
    subtitle: String = "تابع يوميات القرآن والتفسير والأذكار والسنن النبوية على قنواتنا",
    showAdminSetupWhenEmpty: Boolean = false,
    onOpenAdminSetup: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val activeChannels = config.activeChannels()

    if (activeChannels.isEmpty() && !showAdminSetupWhenEmpty) {
        return
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("official_social_channels_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = IslamicGreenLight,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = null,
                            tint = IslamicGreenPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = IslamicGreenPrimary
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (showAdminSetupWhenEmpty && activeChannels.isNotEmpty() && onOpenAdminSetup != null) {
                    IconButton(
                        onClick = onOpenAdminSetup,
                        modifier = Modifier.testTag("social_channels_admin_edit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "تعديل روابط القنوات",
                            tint = IslamicGreenPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (activeChannels.isNotEmpty()) {
                val rows = activeChannels.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { item ->
                                SocialChannelActionPill(
                                    item = item,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        SadafSocialPublisher.openSocialChannelUrl(
                                            context = context,
                                            rawUrl = item.url,
                                            platformTitle = item.labelArabic
                                        )
                                    }
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else if (showAdminSetupWhenEmpty) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = IslamicGoldLight.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "لم تُضف روابط قنواتك بعد (تلجرام، واتساب، فيسبوك، إنستغرام، يوتيوب، تيك توك، منصة X أو موقعك).",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (onOpenAdminSetup != null) {
                            Button(
                                onClick = onOpenAdminSetup,
                                colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("social_channels_admin_setup_btn")
                            ) {
                                Icon(Icons.Filled.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("أضف روابط قنواتك الآن", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SocialChannelActionPill(
    item: SocialChannelLinkItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val style = brandStyleFor(item.type)
    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Brush.horizontalGradient(style.gradientColors))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("social_channel_btn_${item.type.id}"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = style.icon,
                contentDescription = item.labelArabic,
                tint = style.contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = item.labelArabic,
                color = style.contentColor,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.OpenInNew,
                contentDescription = null,
                tint = style.contentColor.copy(alpha = 0.78f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

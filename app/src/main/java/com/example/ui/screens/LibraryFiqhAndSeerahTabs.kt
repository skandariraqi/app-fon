package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.*
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.IslamicGoldDark
import com.example.ui.theme.IslamicGoldLight
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary

// ==================== Shared Helpers ====================

fun copyLibraryText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("ZadAlMuslimLibrary", text)
    clipboard.setPrimaryClip(clip)
    Toast.makeText(context, "تم النسخ إلى الحافظة بنجاح", Toast.LENGTH_SHORT).show()
}

fun shareLibraryText(context: Context, title: String, body: String) {
    val fullText = buildString {
        append("📚 ").append(title).append("\n\n")
        append(body).append("\n\n")
        append("— من المكتبة الإسلامية الشاملة في تطبيق سَدْف 🕌")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, fullText)
    }
    context.startActivity(Intent.createChooser(intent, "مشاركة الفائدة العلمية"))
}

// ==================== Global Cross-Science Search ====================

data class LibrarySearchHit(
    val id: String,
    val science: String,
    val title: String,
    val subtitle: String,
    val fullBody: String,
    val proof: String = "",
    val sourceRef: String = ""
)

fun searchEntireLibrary(rawQuery: String): List<LibrarySearchHit> {
    val q = rawQuery.trim()
    if (q.length < 2) return emptyList()
    val results = mutableListOf<LibrarySearchHit>()

    AqeedahData.sections.forEach { s ->
        if (s.title.contains(q, true) || s.subtitle.contains(q, true) || s.content.contains(q, true) ||
            s.quranProof.contains(q, true) || s.category.contains(q, true)
        ) {
            results.add(
                LibrarySearchHit(
                    id = "aq_${s.id}",
                    science = "التوحيد والعقيدة • ${s.category}",
                    title = s.title,
                    subtitle = s.subtitle,
                    fullBody = s.content + "\n\n" + s.points.joinToString("\n• ", prefix = "• "),
                    proof = listOf(s.quranProof, s.hadithProof).filter { it.isNotBlank() }.joinToString("\n"),
                    sourceRef = s.sourceRef
                )
            )
        }
    }

    AqeedahData.questionsAndAnswers.forEachIndexed { idx, qa ->
        if (qa.question.contains(q, true) || qa.answer.contains(q, true) || qa.proof.contains(q, true)) {
            results.add(
                LibrarySearchHit(
                    id = "aq_qa_$idx",
                    science = "سؤال وجواب عقدي",
                    title = qa.question,
                    subtitle = qa.answer,
                    fullBody = qa.answer,
                    proof = qa.proof,
                    sourceRef = qa.category
                )
            )
        }
    }

    FiqhData.topics.forEach { f ->
        if (f.title.contains(q, true) || f.summary.contains(q, true) || f.details.contains(q, true) ||
            f.dalil.contains(q, true) || f.book.contains(q, true)
        ) {
            results.add(
                LibrarySearchHit(
                    id = "fiqh_${f.id}",
                    science = "الفقه الميسر • ${f.book}",
                    title = f.title,
                    subtitle = f.summary,
                    fullBody = f.details + "\n\nأهم الضوابط:\n" + f.keyPoints.joinToString("\n• ", prefix = "• ") +
                        if (f.scholarlyNote.isNotBlank()) "\n\nفائدة علمية: ${f.scholarlyNote}" else "",
                    proof = f.dalil,
                    sourceRef = f.rulingBadge
                )
            )
        }
    }

    val allHadiths = listOf(
        "الأربعون النووية" to HadithData.nawawiHadiths,
        "رياض الصالحين" to HadithData.riyadSalihinHadiths,
        "الصحيحين" to HadithData.bukhariHadiths,
        "الأحاديث القدسية" to HadithData.qudsiHadiths
    )
    allHadiths.forEach { (colName, list) ->
        list.forEach { h ->
            if (h.title.contains(q, true) || h.arabicText.contains(q, true) || h.explanation.contains(q, true) ||
                h.narrator.contains(q, true) || h.topic.contains(q, true)
            ) {
                results.add(
                    LibrarySearchHit(
                        id = "hadith_${h.id}",
                        science = "الحديث النبوي • $colName",
                        title = h.title,
                        subtitle = h.explanation,
                        fullBody = "${h.arabicText}\n\nالشرح:\n${h.explanation}\n\nالفوائد:\n" +
                            h.benefits.joinToString("\n• ", prefix = "• "),
                        proof = "${h.source} ${h.hadithNumber}".trim(),
                        sourceRef = h.grade
                    )
                )
            }
        }
    }

    HadithData.terminologyLessons.forEach { t ->
        if (t.title.contains(q, true) || t.summary.contains(q, true) || t.details.contains(q, true)) {
            results.add(
                LibrarySearchHit(
                    id = "term_${t.id}",
                    science = "علم مصطلح الحديث",
                    title = t.title,
                    subtitle = t.summary,
                    fullBody = "${t.details}\n\n${t.example}",
                    sourceRef = t.sourceRef
                )
            )
        }
    }

    TajweedData.rules.forEach { r ->
        if (r.title.contains(q, true) || r.summary.contains(q, true) || r.detail.contains(q, true) ||
            r.category.contains(q, true) || r.letters.contains(q, true)
        ) {
            results.add(
                LibrarySearchHit(
                    id = "taj_${r.id}",
                    science = "أحكام التلاوة • ${r.category}",
                    title = r.title,
                    subtitle = r.summary,
                    fullBody = "الحروف: ${r.letters}\n\n${r.detail}" +
                        if (r.commonMistake.isNotBlank()) "\n\nتنبيه شائع: ${r.commonMistake}" else "",
                    proof = r.poemVerse,
                    sourceRef = r.category
                )
            )
        }
    }

    SeerahAndTazkiyahData.seerahStages.forEach { st ->
        if (st.title.contains(q, true) || st.summary.contains(q, true) || st.details.contains(q, true) ||
            st.eraBadge.contains(q, true)
        ) {
            results.add(
                LibrarySearchHit(
                    id = "seerah_${st.id}",
                    science = "السيرة النبوية • ${st.eraBadge}",
                    title = st.title,
                    subtitle = st.summary,
                    fullBody = st.details + "\n\nالدروس والعبر:\n" + st.lessons.joinToString("\n• ", prefix = "• "),
                    sourceRef = "${st.yearLabel} • ${st.sourceRef}"
                )
            )
        }
    }

    SeerahAndTazkiyahData.tazkiyahChapters.forEach { ch ->
        if (ch.title.contains(q, true) || ch.subtitle.contains(q, true) || ch.content.contains(q, true)) {
            results.add(
                LibrarySearchHit(
                    id = "taz_${ch.id}",
                    science = "التزكية والأخلاق",
                    title = ch.title,
                    subtitle = ch.subtitle,
                    fullBody = ch.content + "\n\nخطوات عملية:\n" + ch.practicalSteps.joinToString("\n• ", prefix = "• "),
                    proof = "${ch.quranProof}\n${ch.hadithProof}",
                    sourceRef = "أعمال القلوب"
                )
            )
        }
    }

    BookletsData.booklets.forEach { b ->
        if (b.title.contains(q, true) || b.summary.contains(q, true)) {
            results.add(
                LibrarySearchHit(
                    id = "book_${b.id}",
                    science = "الكتيبات العملية",
                    title = b.title,
                    subtitle = b.summary,
                    fullBody = b.steps.joinToString("\n\n") { "${it.stepTitle}\n${it.description}\n${it.duaOrDhikr}" },
                    sourceRef = b.authorOrSource
                )
            )
        }
    }

    NamesOfAllahData.names.forEach { n ->
        if (n.name.contains(q, true) || n.meaning.contains(q, true)) {
            results.add(
                LibrarySearchHit(
                    id = "name_${n.id}",
                    science = "أسماء الله الحسنى",
                    title = "اسم الله: ${n.name}",
                    subtitle = n.meaning,
                    fullBody = n.meaning,
                    proof = n.quranProof,
                    sourceRef = "الاسم رقم ${n.id}"
                )
            )
        }
    }

    QuranSciencesData.quranSciences.forEach { qs ->
        if (qs.title.contains(q, true) || qs.summary.contains(q, true) || qs.details.contains(q, true) || qs.badge.contains(q, true)) {
            results.add(
                LibrarySearchHit(
                    id = "qs_${qs.id}",
                    science = "علوم القرآن • ${qs.badge}",
                    title = qs.title,
                    subtitle = qs.summary,
                    fullBody = qs.details + "\n\n" + qs.keyPoints.joinToString("\n• ", prefix = "• "),
                    proof = qs.proof,
                    sourceRef = qs.sourceRef
                )
            )
        }
    }

    QuranSciencesData.usulLessons.forEach { u ->
        if (u.title.contains(q, true) || u.summary.contains(q, true) || u.details.contains(q, true) || u.badge.contains(q, true)) {
            results.add(
                LibrarySearchHit(
                    id = "usul_${u.id}",
                    science = "أصول الفقه • ${u.badge}",
                    title = u.title,
                    subtitle = u.summary,
                    fullBody = "${u.details}\n\nمثال تطبيقي: ${u.example}",
                    sourceRef = u.sourceRef
                )
            )
        }
    }

    QuranSciencesData.contemporaryFatwas.forEach { f ->
        if (f.question.contains(q, true) || f.rulingSummary.contains(q, true) || f.detailedAnswer.contains(q, true) || f.category.contains(q, true)) {
            results.add(
                LibrarySearchHit(
                    id = "fatwa_${f.id}",
                    science = "فتاوى معاصرة • ${f.category}",
                    title = f.question,
                    subtitle = f.rulingSummary,
                    fullBody = f.detailedAnswer,
                    proof = f.dalil,
                    sourceRef = f.referenceCouncil
                )
            )
        }
    }

    ProphetsAndNationsData.prophetStories.forEach { p ->
        if (p.name.contains(q, true) || p.titleBadge.contains(q, true) || p.nationOrPlace.contains(q, true) || p.summary.contains(q, true) || p.storyDetails.contains(q, true)) {
            results.add(
                LibrarySearchHit(
                    id = "prophet_${p.id}",
                    science = "سير الأنبياء • ${p.titleBadge}",
                    title = p.name,
                    subtitle = p.summary,
                    fullBody = p.storyDetails + "\n\n" + p.lessons.joinToString("\n• ", prefix = "• "),
                    proof = p.quranProof,
                    sourceRef = p.sourceRef
                )
            )
        }
    }

    ProphetsAndNationsData.nationStories.forEach { n ->
        if (n.title.contains(q, true) || n.surahBadge.contains(q, true) || n.summary.contains(q, true) || n.details.contains(q, true)) {
            results.add(
                LibrarySearchHit(
                    id = "nation_${n.id}",
                    science = "قصص الأقوام • ${n.surahBadge}",
                    title = n.title,
                    subtitle = n.summary,
                    fullBody = n.details + "\n\n" + n.lessons.joinToString("\n• ", prefix = "• "),
                    proof = n.quranProof,
                    sourceRef = n.sourceRef
                )
            )
        }
    }

    CompanionsAndSalafData.biographies.forEach { b ->
        if (b.name.contains(q, true) || b.titleBadge.contains(q, true) || b.group.contains(q, true) || b.summary.contains(q, true) || b.biography.contains(q, true)) {
            results.add(
                LibrarySearchHit(
                    id = "bio_${b.id}",
                    science = b.group,
                    title = "${b.name} (${b.titleBadge})",
                    subtitle = b.summary,
                    fullBody = b.biography + "\n\n" + b.keyLessons.joinToString("\n• ", prefix = "• "),
                    proof = b.virtueProof,
                    sourceRef = b.sourceRef
                )
            )
        }
    }

    return results
}

fun resolveSavedLibraryItems(savedIds: Set<String>): List<LibrarySearchHit> {
    if (savedIds.isEmpty()) return emptyList()
    val list = mutableListOf<LibrarySearchHit>()

    AqeedahData.sections.filter { "aq_${it.id}" in savedIds }.forEach { s ->
        list.add(
            LibrarySearchHit(
                id = "aq_${s.id}",
                science = "التوحيد والعقيدة",
                title = s.title,
                subtitle = s.subtitle,
                fullBody = s.content + "\n\n" + s.points.joinToString("\n• ", prefix = "• "),
                proof = listOf(s.quranProof, s.hadithProof).filter { it.isNotBlank() }.joinToString("\n"),
                sourceRef = s.sourceRef
            )
        )
    }

    FiqhData.topics.filter { "fiqh_${it.id}" in savedIds }.forEach { f ->
        list.add(
            LibrarySearchHit(
                id = "fiqh_${f.id}",
                science = "الفقه • ${f.book}",
                title = f.title,
                subtitle = f.summary,
                fullBody = f.details + "\n\n" + f.keyPoints.joinToString("\n• ", prefix = "• "),
                proof = f.dalil,
                sourceRef = f.rulingBadge
            )
        )
    }

    val allHadiths = HadithData.nawawiHadiths + HadithData.riyadSalihinHadiths +
        HadithData.bukhariHadiths + HadithData.qudsiHadiths
    allHadiths.filter { "hadith_${it.id}" in savedIds }.forEach { h ->
        list.add(
            LibrarySearchHit(
                id = "hadith_${h.id}",
                science = "الحديث النبوي • ${h.grade}",
                title = h.title,
                subtitle = h.explanation,
                fullBody = "${h.arabicText}\n\n${h.explanation}",
                proof = "${h.source} ${h.hadithNumber}".trim(),
                sourceRef = h.narrator
            )
        )
    }

    TajweedData.rules.filter { "taj_${it.id}" in savedIds }.forEach { r ->
        list.add(
            LibrarySearchHit(
                id = "taj_${r.id}",
                science = "أحكام التلاوة",
                title = r.title,
                subtitle = r.summary,
                fullBody = "الحروف: ${r.letters}\n\n${r.detail}",
                proof = r.poemVerse,
                sourceRef = r.category
            )
        )
    }

    SeerahAndTazkiyahData.seerahStages.filter { "seerah_${it.id}" in savedIds }.forEach { st ->
        list.add(
            LibrarySearchHit(
                id = "seerah_${st.id}",
                science = "السيرة النبوية",
                title = st.title,
                subtitle = st.summary,
                fullBody = st.details + "\n\n" + st.lessons.joinToString("\n• ", prefix = "• "),
                sourceRef = st.sourceRef
            )
        )
    }

    SeerahAndTazkiyahData.tazkiyahChapters.filter { "taz_${it.id}" in savedIds }.forEach { ch ->
        list.add(
            LibrarySearchHit(
                id = "taz_${ch.id}",
                science = "التزكية والأخلاق",
                title = ch.title,
                subtitle = ch.subtitle,
                fullBody = ch.content,
                proof = "${ch.quranProof}\n${ch.hadithProof}",
                sourceRef = "أعمال القلوب"
            )
        )
    }

    QuranSciencesData.quranSciences.filter { "qs_${it.id}" in savedIds }.forEach { qs ->
        list.add(
            LibrarySearchHit(
                id = "qs_${qs.id}",
                science = "علوم القرآن",
                title = qs.title,
                subtitle = qs.summary,
                fullBody = qs.details,
                proof = qs.proof,
                sourceRef = qs.sourceRef
            )
        )
    }

    QuranSciencesData.usulLessons.filter { "usul_${it.id}" in savedIds }.forEach { u ->
        list.add(
            LibrarySearchHit(
                id = "usul_${u.id}",
                science = "أصول الفقه",
                title = u.title,
                subtitle = u.summary,
                fullBody = "${u.details}\n\n${u.example}",
                sourceRef = u.sourceRef
            )
        )
    }

    QuranSciencesData.contemporaryFatwas.filter { "fatwa_${it.id}" in savedIds }.forEach { f ->
        list.add(
            LibrarySearchHit(
                id = "fatwa_${f.id}",
                science = "فتاوى معاصرة",
                title = f.question,
                subtitle = f.rulingSummary,
                fullBody = f.detailedAnswer,
                proof = f.dalil,
                sourceRef = f.referenceCouncil
            )
        )
    }

    ProphetsAndNationsData.prophetStories.filter { "prophet_${it.id}" in savedIds }.forEach { p ->
        list.add(
            LibrarySearchHit(
                id = "prophet_${p.id}",
                science = "سير الأنبياء",
                title = p.name,
                subtitle = p.summary,
                fullBody = p.storyDetails + "\n\n" + p.lessons.joinToString("\n• ", prefix = "• "),
                proof = p.quranProof,
                sourceRef = p.sourceRef
            )
        )
    }

    ProphetsAndNationsData.nationStories.filter { "nation_${it.id}" in savedIds }.forEach { n ->
        list.add(
            LibrarySearchHit(
                id = "nation_${n.id}",
                science = "قصص الأقوام",
                title = n.title,
                subtitle = n.summary,
                fullBody = n.details + "\n\n" + n.lessons.joinToString("\n• ", prefix = "• "),
                proof = n.quranProof,
                sourceRef = n.sourceRef
            )
        )
    }

    CompanionsAndSalafData.biographies.filter { "bio_${it.id}" in savedIds }.forEach { b ->
        list.add(
            LibrarySearchHit(
                id = "bio_${b.id}",
                science = b.group,
                title = b.name,
                subtitle = b.summary,
                fullBody = b.biography + "\n\n" + b.keyLessons.joinToString("\n• ", prefix = "• "),
                proof = b.virtueProof,
                sourceRef = b.sourceRef
            )
        )
    }

    return list
}

@Composable
fun GlobalLibrarySearchResults(
    query: String,
    savedIds: Set<String>,
    onToggleSave: (String) -> Unit
) {
    val context = LocalContext.current
    val hits = remember(query) { searchEntireLibrary(query) }
    var activeHit by remember { mutableStateOf<LibrarySearchHit?>(null) }

    if (activeHit != null) {
        LibraryDetailDialog(
            hit = activeHit!!,
            isSaved = activeHit!!.id in savedIds,
            onToggleSave = { onToggleSave(activeHit!!.id) },
            onDismiss = { activeHit = null }
        )
    }

    if (hits.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Filled.SearchOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "لا توجد نتائج مطابقة لـ «$query»",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "جرّب كلمات مثل: التوحيد، الوضوء، الصلاة، الزكاة، الإخفاء، المد، بدر، الإخلاص",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "نتائج البحث الشامل في جميع العلوم (${hits.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = IslamicGreenPrimary,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
            }

            items(hits, key = { it.id }) { hit ->
                val isSaved = hit.id in savedIds
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { activeHit = hit }
                        .testTag("library_search_hit_${hit.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = IslamicGreenLight,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = hit.science,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGreenPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { onToggleSave(hit.id) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                        contentDescription = "حفظ في المفضلة",
                                        tint = if (isSaved) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { shareLibraryText(context, hit.title, "${hit.fullBody}\n${hit.proof}") },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Share,
                                        contentDescription = "مشاركة",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = hit.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = hit.subtitle,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun LibraryDetailDialog(
    hit: LibrarySearchHit,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(listOf(IslamicGreenPrimary, Color(0xFF0B3D24)))
                        )
                        .padding(16.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = hit.science,
                                    color = Color(0xFFFDE68A),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.White)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = hit.title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            lineHeight = 26.sp
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    if (hit.proof.isNotBlank()) {
                        Surface(
                            color = IslamicGoldLight,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = hit.proof,
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                lineHeight = 25.sp,
                                color = IslamicGoldDark,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Text(
                        text = hit.fullBody,
                        fontSize = 14.sp,
                        lineHeight = 23.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (hit.sourceRef.isNotBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "المصدر والدرجة: ${hit.sourceRef}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IslamicGreenPrimary
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LibraryListenButton(
                        itemId = hit.id,
                        title = hit.title,
                        fullText = "${hit.fullBody}. ${hit.proof}"
                    )
                    OutlinedButton(
                        onClick = onToggleSave,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isSaved) "محفوظ" else "حفظ", fontSize = 11.5.sp)
                    }
                    Button(
                        onClick = { shareLibraryText(context, hit.title, "${hit.fullBody}\n\n${hit.proof}") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("مشاركة", fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

// ==================== Fiqh Encyclopedia Tab ====================

@Composable
fun FiqhTab(
    savedIds: Set<String>,
    onToggleSave: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedBook by remember { mutableStateOf<String?>(null) }
    var showWuduPrayerGuide by remember { mutableStateOf(false) }
    var wuduGuideInitialTab by remember { mutableIntStateOf(0) }

    val topics = remember(selectedBook) {
        if (selectedBook == null) FiqhData.topics else FiqhData.topics.filter { it.book == selectedBook }
    }

    if (showWuduPrayerGuide) {
        WuduPrayerStepGuideDialog(
            initialTab = wuduGuideInitialTab,
            onDismiss = { showWuduPrayerGuide = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(listOf(IslamicGreenPrimary, Color(0xFF14532D)))
                        )
                        .padding(16.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Gavel, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "موسوعة الفقه الإسلامي الميسر بالدليل",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "أحكام الطهارة والصلاة والزكاة والصيام والحج والمعاملات والقواعد الفقهية الخمس الكبرى موثقة من الكتاب والسنة.",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = Color(0xFFD1FAE5)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            // Step-by-step Wudu & Prayer Visual/Audio Guide Banner
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fiqh_wudu_prayer_guide_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = IslamicGoldLight),
                border = BorderStroke(1.dp, IslamicGoldPrimary.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = IslamicGoldDark, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "دليل تعليم الوضوء والصلاة خطوة بخطوة",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = IslamicGoldDark
                            )
                            Text(
                                text = "خطوات مرقّمة بالأدعية المأثورة والتنبيهات الصوتية للناشئة والكبار",
                                fontSize = 11.5.sp,
                                color = Color(0xFF78350F)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                wuduGuideInitialTab = 0
                                showWuduPrayerGuide = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("fiqh_open_wudu_guide_btn")
                        ) {
                            Text("تعلّم الوضوء", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                wuduGuideInitialTab = 1
                                showWuduPrayerGuide = true
                            },
                            border = BorderStroke(1.2.dp, IslamicGreenPrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("fiqh_open_prayer_guide_btn")
                        ) {
                            Text("صفة الصلاة ﷺ", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = IslamicGreenPrimary)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedBook == null,
                        onClick = { selectedBook = null },
                        label = { Text("جميع الكتب (${FiqhData.topics.size})") },
                        modifier = Modifier.testTag("fiqh_filter_all")
                    )
                }
                items(FiqhData.books) { book ->
                    FilterChip(
                        selected = selectedBook == book,
                        onClick = { selectedBook = book },
                        label = { Text(book) },
                        modifier = Modifier.testTag("fiqh_filter_$book")
                    )
                }
            }
        }

        items(topics, key = { it.id }) { topic ->
            var isExpanded by remember { mutableStateOf(false) }
            val saveKey = "fiqh_${topic.id}"
            val isSaved = saveKey in savedIds

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .testTag("fiqh_topic_${topic.id}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(color = IslamicGreenLight, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = topic.book,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGreenPrimary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Surface(color = IslamicGoldLight, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = topic.rulingBadge,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslamicGoldDark,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onToggleSave(saveKey) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = "حفظ المسألة الفقهية",
                                tint = if (isSaved) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = topic.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = IslamicGoldPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = topic.summary,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    AnimatedVisibility(visible = isExpanded) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            Divider()
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = topic.details,
                                fontSize = 13.5.sp,
                                lineHeight = 22.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = IslamicGoldLight,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "الدليل الشرعي:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFB45309)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = topic.dalil,
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 15.sp,
                                        lineHeight = 23.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF78350F)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "أهم الضوابط والمسائل العملية:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = IslamicGreenPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            topic.keyPoints.forEach { pt ->
                                Text(
                                    text = "• $pt",
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }

                            if (topic.scholarlyNote.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    color = IslamicGreenLight.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "💡 فائدة علمية: ${topic.scholarlyNote}",
                                        fontSize = 12.5.sp,
                                        lineHeight = 19.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = IslamicGreenPrimary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LibraryListenButton(
                                    itemId = saveKey,
                                    title = topic.title,
                                    fullText = "${topic.details}. الدليل الشرعي: ${topic.dalil}. الضوابط العملية: ${topic.keyPoints.joinToString(". ")}"
                                )
                                FilledTonalButton(
                                    onClick = {
                                        copyLibraryText(
                                            context,
                                            "${topic.title}\n\n${topic.details}\n\nالدليل: ${topic.dalil}"
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("نسخ", fontSize = 12.sp)
                                }
                                Button(
                                    onClick = {
                                        shareLibraryText(
                                            context,
                                            "${topic.book} — ${topic.title}",
                                            "${topic.details}\n\nالدليل:\n${topic.dalil}"
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = IslamicGreenPrimary)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("مشاركة", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

// ==================== Seerah & Tazkiyah Tab ====================

@Composable
fun SeerahAndTazkiyahTab(
    savedIds: Set<String>,
    onToggleSave: (String) -> Unit
) {
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) }

    val subTabRow: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                label = {
                    Text(
                        "السيرة النبوية (${SeerahAndTazkiyahData.seerahStages.size})",
                        fontSize = 12.5.sp,
                        maxLines = 1
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("seerah_subtab_0")
            )
            FilterChip(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                label = {
                    Text(
                        "التزكية والأخلاق (${SeerahAndTazkiyahData.tazkiyahChapters.size})",
                        fontSize = 12.5.sp,
                        maxLines = 1
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("seerah_subtab_1")
            )
        }
    }

    if (subTab == 0) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { subTabRow() }
            items(SeerahAndTazkiyahData.seerahStages, key = { it.id }) { stage ->
                    var isExpanded by remember { mutableStateOf(false) }
                    val saveKey = "seerah_${stage.id}"
                    val isSaved = saveKey in savedIds

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isExpanded = !isExpanded }
                            .testTag("seerah_stage_${stage.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(color = IslamicGreenLight, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = stage.eraBadge,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGreenPrimary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(color = IslamicGoldLight, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = stage.yearLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGoldDark,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onToggleSave(saveKey) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                        contentDescription = "حفظ",
                                        tint = if (isSaved) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stage.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stage.summary,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            AnimatedVisibility(visible = isExpanded) {
                                Column(modifier = Modifier.padding(top = 10.dp)) {
                                    Divider()
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stage.details,
                                        fontSize = 13.5.sp,
                                        lineHeight = 22.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "الدروس والعبر المستفادة:",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = IslamicGreenPrimary
                                    )
                                    stage.lessons.forEach { lesson ->
                                        Text(
                                            text = "• $lesson",
                                            fontSize = 13.sp,
                                            lineHeight = 20.sp,
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "المصدر: ${stage.sourceRef}",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = IslamicGoldPrimary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LibraryListenButton(
                                            itemId = saveKey,
                                            title = stage.title,
                                            fullText = "${stage.details}. الدروس والعبر: ${stage.lessons.joinToString(". ")}"
                                        )
                                        TextButton(
                                            onClick = {
                                                shareLibraryText(
                                                    context,
                                                    stage.title,
                                                    "${stage.details}\n\nالمصدر: ${stage.sourceRef}"
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("مشاركة", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { subTabRow() }
                items(SeerahAndTazkiyahData.tazkiyahChapters, key = { it.id }) { chapter ->
                    val saveKey = "taz_${chapter.id}"
                    val isSaved = saveKey in savedIds

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tazkiyah_chapter_${chapter.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = chapter.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = IslamicGreenPrimary
                                    )
                                    Text(
                                        text = chapter.subtitle,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleSave(saveKey) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                        contentDescription = "حفظ",
                                        tint = if (isSaved) IslamicGoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = chapter.content,
                                fontSize = 13.5.sp,
                                lineHeight = 21.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = IslamicGoldLight,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = chapter.quranProof,
                                        fontFamily = AmiriFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = IslamicGoldDark
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = chapter.hadithProof,
                                        fontSize = 12.5.sp,
                                        color = Color(0xFF78350F)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "خطوات عملية لتطبيقها يومياً:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = IslamicGreenPrimary
                            )
                            chapter.practicalSteps.forEach { step ->
                                Text(
                                    text = "✓ $step",
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LibraryListenButton(
                                itemId = saveKey,
                                title = chapter.title,
                                fullText = "${chapter.content}. ${chapter.quranProof}. ${chapter.hadithProof}. خطوات عملية: ${chapter.practicalSteps.joinToString(". ")}"
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
}

// ==================== Interactive Sourced Islamic Quiz Dialog ====================

@Composable
fun IslamicKnowledgeQuizDialog(
    userPrefs: com.example.service.UserPreferencesRepository? = null,
    onDismiss: () -> Unit
) {
    IslamicQuizGameDialog(userPrefs = userPrefs, onDismiss = onDismiss)
}

// ==================== Saved Favorites Dialog ====================

@Composable
fun SavedLibraryDialog(
    savedIds: Set<String>,
    onToggleSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val savedItems = remember(savedIds) { resolveSavedLibraryItems(savedIds) }
    var activeHit by remember { mutableStateOf<LibrarySearchHit?>(null) }

    if (activeHit != null) {
        LibraryDetailDialog(
            hit = activeHit!!,
            isSaved = activeHit!!.id in savedIds,
            onToggleSave = { onToggleSave(activeHit!!.id) },
            onDismiss = { activeHit = null }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.82f)
                .testTag("saved_library_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(IslamicGreenPrimary)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, tint = Color(0xFFFDE68A))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "المفضلة العلمية المحفوظة (${savedItems.size})",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.White)
                    }
                }

                if (savedItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Filled.BookmarkBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "لم تحفظ أي مسألة أو حديث بعد",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "اضغط على أيقونة الحفظ (Bookmark) في أي درس بالتوحيد أو الفقه أو الحديث أو التجويد أو السيرة للرجوع إليه سريعاً.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(savedItems, key = { it.id }) { item ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeHit = item },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.science,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGreenPrimary
                                        )
                                        Text(
                                            text = item.title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { onToggleSave(item.id) }) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = "إزالة من المفضلة",
                                            tint = Color(0xFFDC2626)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

package id.bulurebus.floodprint.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.mikepenz.markdown.m3.Markdown
import id.bulurebus.floodprint.data.Alert
import id.bulurebus.floodprint.data.Level
import id.bulurebus.floodprint.data.MediaItem
import id.bulurebus.floodprint.data.NewsFilter
import id.bulurebus.floodprint.data.Repo
import id.bulurebus.floodprint.data.Rss
import id.bulurebus.floodprint.data.Site
import id.bulurebus.floodprint.data.Topic

@Composable
private fun Screen(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
fun rememberOpener(): (String) -> Unit {
    val context = LocalContext.current
    return { url ->
        if (url.startsWith("https://") || url.startsWith("http://")) {
            CustomTabsIntent.Builder().build().launchUrl(context, url.toUri())
        }
    }
}

// ---------------------------------------------------------------- peringatan
@Composable
fun AlertRow(alert: Alert, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        LevelBadge(alert.level)
        Text(alert.siteName, fontWeight = FontWeight.Bold)
        Hint("${alert.cause.label} · air ${cm(alert.waterLevelCm)} cm")
        Hint(formatTime(alert.createdAt) + if (alert.resolvedAt != null) " · selesai" else "")
    }
}

@Composable
fun AlertsScreen(alerts: List<Alert>?, onOpen: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf<Level?>(null) }
    val shown = alerts.orEmpty().filter { filter == null || it.level == filter }
    Screen {
        item { Heading("Peringatan") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf(null) + Level.entries.reversed()).forEach { level ->
                    FilterChip(selected = filter == level, onClick = { filter = level }, label = { Text(level?.label ?: "Semua") })
                }
            }
        }
        if (alerts == null) item { Hint("Memuat peringatan…") }
        else if (shown.isEmpty()) item { Hint("Belum ada peringatan.") }
        items(shown, key = { it.id }) { alert -> AlertRow(alert) { onOpen(alert.id) } }
    }
}

private fun advice(level: Level) = when (level) {
    Level.GREEN -> listOf("Jaga saluran tetap bersih dari sampah dan lumpur.", "Siapkan tas siaga dan ketahui rute ke tempat yang lebih tinggi.")
    Level.YELLOW -> listOf("Pantau informasi resmi, misalnya BPBD setempat.", "Pindahkan dokumen penting ke tempat lebih tinggi.", "Laporkan ke petugas agar saluran diperiksa.")
    Level.RED -> listOf("Bersiap pindah ke tempat lebih tinggi dan ikuti arahan petugas.", "Jangan menyentuh peralatan listrik saat berdiri di air.", "Jangan berjalan atau berkendara menerjang arus.")
}

@Composable
fun AlertDetail(alert: Alert, site: Site?, onBack: () -> Unit) {
    Screen {
        item { TextButton(onClick = onBack) { Text("← Kembali") } }
        item {
            Panel {
                LevelBadge(alert.level)
                Text(alert.siteName, style = MaterialTheme.typography.headlineSmall)
                site?.address?.takeIf { it.isNotBlank() }?.let { Hint(it) }
                Text(alert.message)
                Hint("Waktu: ${formatTime(alert.createdAt)}")
                Hint("Penyebab: ${alert.cause.label}")
                Hint("Tinggi air: ${cm(alert.waterLevelCm)} cm dari batas ${cm(alert.limitCm)} cm")
                alert.minutesToOverflow?.let { Hint("Perkiraan meluap: $it menit") }
                Hint("Status: " + (alert.resolvedAt?.let { "Selesai ${formatTime(it)}" } ?: "Masih berlangsung"))
            }
        }
        item {
            Panel {
                Text("Saran tindakan", style = MaterialTheme.typography.titleMedium)
                advice(alert.level).forEach { Text("• $it") }
            }
        }
    }
}

// ---------------------------------------------------------------- berita
private data class Story(val key: String, val title: String, val meta: String, val image: String?, val onClick: () -> Unit)

/** Berita pertama besar selebar layar. */
@Composable
private fun Lead(story: Story) {
    Column(Modifier.fillMaxWidth().clickable(onClick = story.onClick)) {
        if (story.image != null && story.image.startsWith("http")) {
            AsyncImage(story.image, null, Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(bottomEnd = 36.dp)), contentScale = ContentScale.Crop)
        }
        Text(story.title, Modifier.padding(start = 16.dp, end = 40.dp, top = 12.dp), fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.ExtraBold)
        Text(story.meta, Modifier.padding(start = 16.dp, bottom = 12.dp, top = 4.dp), color = Muted, fontSize = 12.sp)
    }
}

/** Sisanya baris dengan foto kecil, posisinya selang-seling. */
@Composable
private fun StoryRow(story: Story, flipped: Boolean) {
    val image: @Composable () -> Unit = {
        if (story.image != null && story.image.startsWith("http")) {
            AsyncImage(story.image, null, Modifier.size(if (flipped) 76.dp else 104.dp, if (flipped) 76.dp else 88.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
        }
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = story.onClick).padding(start = if (flipped) 40.dp else 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!flipped) image()
        Column(Modifier.weight(1f)) {
            Text(story.title, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(story.meta, color = Muted, fontSize = 12.sp)
        }
        if (flipped) image()
    }
}

@Composable
fun NewsScreen() {
    val posts by remember { Repo.posts() }.collectAsState(emptyList())
    val filter by remember { Repo.newsFilter() }.collectAsState(NewsFilter())
    var reload by remember { mutableIntStateOf(0) }
    val media by produceState<Result<List<MediaItem>?>?>(null, reload) {
        value = null
        value = Result.success(Rss.load())
    }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = rememberOpener()
    val post = posts.firstOrNull { it.id == openId }

    if (post != null) {
        BackHandler { openId = null }
        Screen {
            item { TextButton(onClick = { openId = null }) { Text("← Semua berita") } }
            item {
                Panel {
                    Text(post.title, style = MaterialTheme.typography.headlineSmall)
                    Hint(formatTime(post.publishedAt))
                    if (post.imageUrl.startsWith("http")) AsyncImage(post.imageUrl, null, Modifier.fillMaxWidth())
                    Markdown(post.body)
                    if (post.url.startsWith("http")) OutlinedButton(onClick = { open(post.url) }) { Text("Baca sumber") }
                }
            }
        }
        return
    }

    val items = media?.getOrNull()?.filter { Rss.matches(it, filter) && it.url !in filter.hiddenUrls && it.source !in filter.hiddenSources }
    val stories = posts.map { p -> Story(p.id, p.title, "FloodPrint · ${formatTime(p.publishedAt)}", p.imageUrl) { openId = p.id } } +
        items.orEmpty().map { m -> Story(m.url, m.title, "${m.source} · ${formatTime(m.publishedAt)}", m.imageUrl) { open(m.url) } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Text("Berita banjir", Modifier.padding(16.dp), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold) }
        stories.firstOrNull()?.let { first -> item(key = first.key) { Lead(first) } }
        itemsIndexed(stories.drop(1), key = { _, s -> s.key }) { index, story -> StoryRow(story, flipped = index % 2 == 1) }
        if (media == null) item { Text("Memuat berita media…", Modifier.padding(16.dp), color = Muted) }
        else if (items == null) item { TextButton(onClick = { reload++ }) { Text("Berita media gagal dimuat. Coba lagi") } }
        else if (stories.isEmpty()) item { Text("Belum ada berita yang cocok.", Modifier.padding(16.dp), color = Muted) }
        item { Text("Sumber: ${Rss.sources.joinToString { it.first }}. Isi lengkap dibaca di situs masing-masing.", Modifier.padding(16.dp), color = Muted, fontSize = 12.sp) }
    }
}

// ---------------------------------------------------------------- edukasi
@Composable
fun EducationScreen() {
    val topics by remember { Repo.topics() }.collectAsState(null)
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val topic = topics?.firstOrNull { it.id == openId }

    if (topic != null) {
        BackHandler { openId = null }
        TopicScreen(topic) { openId = null }
        return
    }
    Screen {
        item { Heading("Edukasi banjir") }
        if (topics == null) item { Hint("Memuat materi…") }
        else if (topics!!.isEmpty()) item { Hint("Belum ada materi.") }
        items(topics.orEmpty(), key = { it.id }) { t ->
            Panel(onClick = { openId = t.id }) {
                Text(t.title, fontWeight = FontWeight.Bold)
                Hint(t.summary)
            }
        }
    }
}

@Composable
private fun TopicScreen(topic: Topic, onBack: () -> Unit) {
    val answers = remember(topic.id) { mutableStateMapOf<Int, Int>() }
    val open = rememberOpener()
    Screen {
        item { TextButton(onClick = onBack) { Text("← Semua topik") } }
        item {
            Panel {
                Text(topic.title, style = MaterialTheme.typography.headlineSmall)
                if (topic.quiz.isEmpty()) Markdown(topic.body) else Text(topic.summary)
            }
        }
        topic.quiz.forEachIndexed { index, q ->
            item {
                Panel { QuizQuestion(index, q.question, q.options, q.answer, q.explanation, answers[index]) { answers[index] = it } }
            }
        }
        if (topic.quiz.isNotEmpty() && answers.size == topic.quiz.size) {
            item {
                Panel {
                    Text("Skor kamu: ${topic.quiz.indices.count { answers[it] == topic.quiz[it].answer }} dari ${topic.quiz.size}", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { answers.clear() }) { Text("Ulangi kuis") }
                }
            }
        }
        if (topic.sources.isNotEmpty()) {
            item {
                Panel {
                    Text("Sumber", style = MaterialTheme.typography.titleMedium)
                    topic.sources.forEach { source -> TextButton(onClick = { open(source.url) }) { Text(source.label) } }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.QuizQuestion(index: Int, question: String, options: List<String>, answer: Int, explanation: String, chosen: Int?, onChoose: (Int) -> Unit) {
    Text("${index + 1}. $question", fontWeight = FontWeight.Bold)
    options.forEachIndexed { i, option ->
        val mark = when {
            chosen == null -> ""
            i == answer -> "✓ "
            i == chosen -> "✗ "
            else -> ""
        }
        OutlinedButton(onClick = { if (chosen == null) onChoose(i) }, modifier = Modifier.fillMaxWidth()) { Text(mark + option) }
    }
    if (chosen != null) Hint((if (chosen == answer) "Benar. " else "Belum tepat. ") + explanation)
}

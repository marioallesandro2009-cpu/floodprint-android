package id.bulurebus.floodprint.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.location.LocationManagerCompat
import androidx.core.content.ContextCompat
import id.bulurebus.floodprint.data.Alert
import id.bulurebus.floodprint.data.Cause
import id.bulurebus.floodprint.data.Level
import id.bulurebus.floodprint.data.MediaItem
import id.bulurebus.floodprint.data.NewsFilter
import id.bulurebus.floodprint.data.Question
import id.bulurebus.floodprint.data.Repo
import id.bulurebus.floodprint.data.Rss
import id.bulurebus.floodprint.data.Site
import id.bulurebus.floodprint.data.Source
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TABS = listOf("Peringatan", "Titik", "Berita", "Media", "Edukasi")

@Composable
fun AdminScreen(sites: List<Site>, alerts: List<Alert>) {
    val email by remember { Repo.user() }.collectAsState(null)
    if (email == null) {
        Login()
        return
    }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Hint(email.orEmpty())
            TextButton(onClick = { Repo.logout() }) { Text("Keluar") }
        }
        PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
            TABS.forEachIndexed { i, name -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(name) }) }
        }
        when (tab) {
            0 -> AlertsAdmin(sites, alerts)
            1 -> SitesAdmin(sites)
            2 -> NewsAdmin()
            3 -> MediaAdmin()
            else -> EducationAdmin()
        }
    }
}

@Composable
private fun Login() {
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading("Masuk admin")
        OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Kata sandi") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        if (error.isNotEmpty()) Text(error, color = Danger)
        Button(
            enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                busy = true
                error = ""
                scope.launch {
                    runCatching { Repo.login(email, password) }.onFailure { error = "Email atau kata sandi salah, atau tidak ada internet." }
                    busy = false
                }
            },
        ) { Text("Masuk") }
    }
}

private fun required(value: String?, name: String): String = value?.trim().orEmpty().ifEmpty { throw IllegalArgumentException("$name wajib diisi.") }

private fun number(value: String?, name: String): Double =
    required(value, name).replace(',', '.').toDoubleOrNull() ?: throw IllegalArgumentException("$name harus angka.")

@Composable
private fun AlertsAdmin(sites: List<Site>, alerts: List<Alert>) {
    Crud(
        heading = "Data peringatan",
        fields = listOf(
            Field("siteId", "Titik", Kind.CHOICE, sites.map { it.id to it.name }),
            Field("level", "Level", Kind.CHOICE, Level.entries.map { it.wire to it.label }),
            Field("cause", "Penyebab", Kind.CHOICE, Cause.entries.map { it.wire to it.label }),
            Field("water", "Tinggi air (cm)", Kind.NUMBER),
            Field("limit", "Batas (cm)", Kind.NUMBER),
            Field("minutes", "Menit sampai meluap (boleh kosong)", Kind.NUMBER),
            Field("message", "Pesan", Kind.LONG),
            Field("resolved", "Sudah selesai", Kind.SWITCH),
        ),
        rows = alerts.map {
            Row2(it.id, "${it.level.label} · ${it.siteName}", "${it.cause.label} · ${formatTime(it.createdAt)} · ${if (it.resolvedAt == null) "aktif" else "selesai"}")
        },
        valuesFor = { id ->
            val a = alerts.firstOrNull { it.id == id }
            mapOf(
                "siteId" to (a?.siteId ?: sites.firstOrNull()?.id.orEmpty()),
                "level" to (a?.level ?: Level.YELLOW).wire,
                "cause" to (a?.cause ?: Cause.BLOCKAGE).wire,
                "water" to (a?.waterLevelCm?.toString().orEmpty()),
                "limit" to (a?.limitCm?.toString().orEmpty()),
                "minutes" to (a?.minutesToOverflow?.toString().orEmpty()),
                "message" to a?.message.orEmpty(),
                "resolved" to if (a?.resolvedAt != null) "1" else "",
            )
        },
        onSave = { id, v ->
            val old = alerts.firstOrNull { it.id == id }
            val site = sites.firstOrNull { it.id == v["siteId"] } ?: throw IllegalArgumentException("Pilih titik dulu.")
            val now = System.currentTimeMillis()
            Repo.save(
                "alerts", id,
                mapOf(
                    "siteId" to site.id,
                    "siteName" to site.name,
                    "level" to v["level"],
                    "cause" to v["cause"],
                    "waterLevelCm" to number(v["water"], "Tinggi air"),
                    "limitCm" to number(v["limit"], "Batas"),
                    "minutesToOverflow" to v["minutes"]?.trim()?.toIntOrNull(),
                    "message" to required(v["message"], "Pesan"),
                    "createdAt" to Repo.time(old?.createdAt ?: now),
                    "resolvedAt" to if (v["resolved"] == "1") Repo.time(old?.resolvedAt ?: now) else null,
                ),
            )
            Repo.syncSite(site.id)
            if (old != null && old.siteId != site.id) Repo.syncSite(old.siteId)
        },
        onDelete = { id ->
            val old = alerts.firstOrNull { it.id == id }
            Repo.delete("alerts", id)
            old?.let { Repo.syncSite(it.siteId) }
        },
    )
}

@Composable
private fun SitesAdmin(sites: List<Site>) {
    Crud(
        heading = "Titik pantau",
        fields = listOf(
            Field("name", "Nama titik"),
            Field("address", "Alamat", Kind.LONG),
            Field("lat", "Lintang (latitude)", Kind.NUMBER),
            Field("lng", "Bujur (longitude)", Kind.NUMBER),
        ),
        rows = sites.map { Row2(it.id, it.name, "ID alat: ${it.id} · ${it.address.ifBlank { "Lokasi belum diatur" }}") },
        valuesFor = { id ->
            val s = sites.firstOrNull { it.id == id }
            mapOf(
                "name" to s?.name.orEmpty(),
                "address" to s?.address.orEmpty(),
                "lat" to (s?.takeIf { it.hasLocation }?.lat?.toString().orEmpty()),
                "lng" to (s?.takeIf { it.hasLocation }?.lng?.toString().orEmpty()),
            )
        },
        onSave = { id, v ->
            val data = mutableMapOf<String, Any?>(
                "name" to required(v["name"], "Nama titik"),
                "address" to v["address"].orEmpty().trim(),
                "lat" to (v["lat"]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0),
                "lng" to (v["lng"]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0),
                "updatedAt" to Repo.time(System.currentTimeMillis()),
            )
            if (id == null) data["status"] = Level.GREEN.wire
            Repo.save("sites", id, data)
        },
        onDelete = { Repo.delete("sites", it) },
        formExtra = { LocateButton(it) },
    )
}

/** ESP32 tidak punya GPS: posisi diambil dari HP admin yang berada di samping alat. */
@SuppressLint("MissingPermission")
private fun locate(context: Context, onResult: (lat: Double, lng: Double, accuracy: Float) -> Unit, onFail: (String) -> Unit) {
    val manager = context.getSystemService(LocationManager::class.java)
    val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstOrNull { manager.isProviderEnabled(it) } ?: return onFail("Nyalakan Lokasi/GPS di HP, lalu coba lagi.")
    LocationManagerCompat.getCurrentLocation(manager, provider, null as android.os.CancellationSignal?, ContextCompat.getMainExecutor(context)) { location ->
        if (location == null) onFail("Lokasi belum didapat. Coba di tempat yang lebih terbuka.")
        else onResult(location.latitude, location.longitude, location.accuracy)
    }
}

@Composable
private fun LocateButton(values: SnapshotStateMap<String, String>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("Tekan saat HP berada di dekat alat.") }

    fun start() {
        message = "Mencari lokasi…"
        locate(context, onResult = { lat, lng, accuracy ->
            values["lat"] = String.format(Locale.US, "%.6f", lat)
            values["lng"] = String.format(Locale.US, "%.6f", lng)
            message = "Ketelitian sekitar ${accuracy.toInt()} meter. Mencari alamat…"
            scope.launch {
                val address = withContext(Dispatchers.IO) {
                    runCatching {
                        @Suppress("DEPRECATION")
                        Geocoder(context, Locale.forLanguageTag("id-ID")).getFromLocation(lat, lng, 1)?.firstOrNull()?.getAddressLine(0)
                    }.getOrNull()
                }
                if (address != null) values["address"] = address
                message = "Ketelitian sekitar ${accuracy.toInt()} meter. " +
                    if (address != null) "Periksa alamat, lalu Simpan." else "Alamat tidak ditemukan, isi manual."
            }
        }, onFail = { message = it })
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) start() else message = "Izin lokasi ditolak."
    }
    Column {
        OutlinedButton(onClick = { permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }) {
            Text("Ambil lokasi GPS HP ini")
        }
        Hint(message)
    }
}

@Composable
private fun NewsAdmin() {
    val posts by remember { Repo.posts() }.collectAsState(emptyList())
    Crud(
        heading = "Berita",
        fields = listOf(
            Field("title", "Judul"),
            Field("body", "Isi (markdown)", Kind.LONG),
            Field("imageUrl", "Tautan gambar (boleh kosong)"),
            Field("url", "Tautan sumber (boleh kosong)"),
        ),
        rows = posts.map { Row2(it.id, it.title, formatTime(it.publishedAt)) },
        valuesFor = { id ->
            val p = posts.firstOrNull { it.id == id }
            mapOf("title" to p?.title.orEmpty(), "body" to p?.body.orEmpty(), "imageUrl" to p?.imageUrl.orEmpty(), "url" to p?.url.orEmpty())
        },
        onSave = { id, v ->
            val old = posts.firstOrNull { it.id == id }
            Repo.save(
                "news", id,
                mapOf(
                    "title" to required(v["title"], "Judul"),
                    "body" to required(v["body"], "Isi"),
                    "imageUrl" to v["imageUrl"].orEmpty().trim(),
                    "url" to v["url"].orEmpty().trim(),
                    "publishedAt" to Repo.time(old?.publishedAt ?: System.currentTimeMillis()),
                ),
            )
        },
        onDelete = { Repo.delete("news", it) },
    )
}

@Composable
private fun MediaAdmin() {
    val scope = rememberCoroutineScope()
    val filter by remember { Repo.newsFilter() }.collectAsState(NewsFilter())
    val media by produceState<List<MediaItem>?>(null) { value = Rss.load() }
    var keywords by remember(filter.keywords) { mutableStateOf(filter.keywords.joinToString(", ")) }
    var error by remember { mutableStateOf("") }

    fun save(next: NewsFilter) {
        scope.launch {
            runCatching {
                Repo.save("settings", "news", mapOf("keywords" to next.keywords, "hiddenUrls" to next.hiddenUrls.takeLast(200), "hiddenSources" to next.hiddenSources))
            }.onFailure { error = "Gagal menyimpan." }
        }
    }
    fun toggle(list: List<String>, value: String) = if (value in list) list - value else list + value

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (error.isNotEmpty()) Text(error, color = Danger)
        OutlinedTextField(keywords, { keywords = it }, Modifier.fillMaxWidth(), label = { Text("Kata kunci, pisahkan dengan koma") })
        Button(onClick = { save(filter.copy(keywords = keywords.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() })) }) { Text("Simpan kata kunci") }
        Text("Media yang ditampilkan", fontWeight = FontWeight.Bold)
        Rss.sources.forEach { (name, _) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = name !in filter.hiddenSources, onCheckedChange = { save(filter.copy(hiddenSources = toggle(filter.hiddenSources, name))) })
                Text(name)
            }
        }
        Heading("Berita yang cocok")
        val matched = media?.filter { Rss.matches(it, filter) }
        if (matched == null) Hint("Memuat berita media…")
        matched?.forEach { item ->
            val hidden = item.url in filter.hiddenUrls
            Panel {
                Text(item.title, fontWeight = FontWeight.Bold)
                Hint(item.source + if (hidden) " · disembunyikan" else "")
                TextButton(onClick = { save(filter.copy(hiddenUrls = toggle(filter.hiddenUrls, item.url))) }) { Text(if (hidden) "Tampilkan" else "Sembunyikan") }
            }
        }
    }
}

@Composable
private fun EducationAdmin() {
    val topics by remember { Repo.topics() }.collectAsState(emptyList())
    Crud(
        heading = "Edukasi",
        fields = listOf(
            Field("title", "Judul"),
            Field("order", "Urutan", Kind.NUMBER),
            Field("summary", "Ringkasan", Kind.LONG),
            Field("body", "Isi (markdown)", Kind.LONG),
            Field("sources", "Sumber: Nama | https://…", Kind.LONG),
            Field("quiz", "Kuis: pertanyaan, - pilihan, * benar, = penjelasan", Kind.LONG),
        ),
        rows = topics.map { Row2(it.id, it.title, "Urutan ${it.order}" + if (it.quiz.isNotEmpty()) " · kuis ${it.quiz.size} soal" else "") },
        valuesFor = { id ->
            val t = topics.firstOrNull { it.id == id }
            mapOf(
                "title" to t?.title.orEmpty(),
                "order" to (t?.order ?: (topics.size + 1)).toString(),
                "summary" to t?.summary.orEmpty(),
                "body" to t?.body.orEmpty(),
                "sources" to t?.sources.orEmpty().joinToString("\n") { "${it.label} | ${it.url}" },
                "quiz" to formatQuiz(t?.quiz.orEmpty()),
            )
        },
        onSave = { id, v ->
            Repo.save(
                "education", id,
                mapOf(
                    "title" to required(v["title"], "Judul"),
                    "order" to number(v["order"], "Urutan").toInt(),
                    "summary" to required(v["summary"], "Ringkasan"),
                    "body" to v["body"].orEmpty(),
                    "sources" to parseSources(v["sources"].orEmpty()).map { mapOf("label" to it.label, "url" to it.url) },
                    "quiz" to parseQuiz(v["quiz"].orEmpty()).map {
                        mapOf("question" to it.question, "options" to it.options, "answer" to it.answer, "explanation" to it.explanation)
                    },
                ),
            )
        },
        onDelete = { Repo.delete("education", it) },
    )
}

// Format teks sama dengan web (components/admin/format.ts).
private fun parseSources(text: String) = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
    val cut = line.lastIndexOf('|')
    if (cut < 0) Source(line, "") else Source(line.substring(0, cut).trim(), line.substring(cut + 1).trim())
}

private fun formatQuiz(quiz: List<Question>) = quiz.joinToString("\n\n") { q ->
    (listOf(q.question) + q.options.mapIndexed { i, o -> "${if (i == q.answer) "*" else "-"} $o" } + "= ${q.explanation}").joinToString("\n")
}

private fun parseQuiz(text: String): List<Question> = text.split(Regex("\n\\s*\n"))
    .map { block -> block.lines().map { it.trim() }.filter { it.isNotEmpty() } }
    .filter { it.isNotEmpty() }
    .mapIndexed { n, lines ->
        val choices = lines.drop(1).filter { it.startsWith("-") || it.startsWith("*") }
        val answer = choices.indexOfFirst { it.startsWith("*") }
        require(choices.size >= 2 && answer >= 0) { "Soal kuis ${n + 1}: butuh minimal 2 pilihan dan satu diawali *." }
        Question(lines[0], choices.map { it.drop(1).trim() }, answer, lines.firstOrNull { it.startsWith("=") }?.drop(1)?.trim().orEmpty())
    }

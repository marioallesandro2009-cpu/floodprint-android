package id.bulurebus.floodprint.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.util.Date
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Satu pintu ke Firestore. Cache offline bawaan Firestore dipakai saat tidak ada internet. */
object Repo {
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    private fun <T> watch(query: Query, map: (DocumentSnapshot) -> T): Flow<List<T>> = callbackFlow {
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error == null && snapshot != null) trySend(snapshot.documents.map(map))
        }
        awaitClose { registration.remove() }
    }

    private fun millis(value: Any?): Long? = (value as? Timestamp)?.toDate()?.time
    private fun text(value: Any?) = value as? String ?: ""
    private fun number(value: Any?) = (value as? Number)?.toDouble() ?: 0.0
    private fun strings(value: Any?) = (value as? List<*>)?.filterIsInstance<String>() ?: emptyList()
    private fun maps(value: Any?) = (value as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()

    fun sites(): Flow<List<Site>> = watch(db.collection("sites").orderBy("name")) { d ->
        val r = d.get("reading") as? Map<*, *>
        Site(
            d.id, text(d.get("name")), text(d.get("address")), number(d.get("lat")), number(d.get("lng")),
            Level.from(d.get("status")),
            r?.let { Reading(number(it["h1"]), number(it["h2"]), number(it["limit"]), (it["etaSeconds"] as? Number)?.toInt()) },
            millis(d.get("readingAt")),
        )
    }

    private fun alertQuery() = db.collection("alerts").orderBy("createdAt", Query.Direction.DESCENDING).limit(200)

    private fun alert(d: DocumentSnapshot) = Alert(
        d.id, text(d.get("siteId")), text(d.get("siteName")), Level.from(d.get("level")), Cause.from(d.get("cause")),
        number(d.get("waterLevelCm")), number(d.get("limitCm")), (d.get("minutesToOverflow") as? Number)?.toInt(),
        text(d.get("message")), millis(d.get("createdAt")) ?: 0L, millis(d.get("resolvedAt")),
    )

    fun alerts(): Flow<List<Alert>> = watch(alertQuery(), ::alert)

    fun watchNewAlerts(onNew: (Alert) -> Unit) {
        val seen = mutableSetOf<String>()
        var first = true
        alertQuery().addSnapshotListener { snapshot, _ ->
            val open = snapshot?.documents?.map(::alert)?.filter { it.isOpen } ?: return@addSnapshotListener
            val fresh = open.filter { seen.add("${it.id}:${it.level}") }
            // Saat dibuka, hanya tampilkan yang paling baru agar tidak membanjiri.
            (if (first) fresh.take(1) else fresh).forEach(onNew)
            first = false
        }
    }

    fun posts(): Flow<List<Post>> = watch(db.collection("news").orderBy("publishedAt", Query.Direction.DESCENDING)) { d ->
        Post(d.id, text(d.get("title")), text(d.get("body")), text(d.get("imageUrl")), text(d.get("url")), millis(d.get("publishedAt")) ?: 0L)
    }

    fun topics(): Flow<List<Topic>> = watch(db.collection("education").orderBy("order")) { d ->
        Topic(
            d.id, text(d.get("title")), text(d.get("summary")), text(d.get("body")), number(d.get("order")).toInt(),
            maps(d.get("sources")).map { Source(text(it["label"]), text(it["url"])) },
            maps(d.get("quiz")).map { Question(text(it["question"]), strings(it["options"]), number(it["answer"]).toInt(), text(it["explanation"])) },
        )
    }

    fun newsFilter(): Flow<NewsFilter> = callbackFlow {
        val registration = db.collection("settings").document("news").addSnapshotListener { d, error ->
            if (error == null) {
                trySend(
                    NewsFilter(
                        strings(d?.get("keywords")).ifEmpty { listOf("banjir") },
                        strings(d?.get("hiddenUrls")),
                        strings(d?.get("hiddenSources")),
                    ),
                )
            }
        }
        awaitClose { registration.remove() }
    }

    // ------------------------------------------------------------ tulis (admin)
    fun time(millis: Long) = Timestamp(Date(millis))

    suspend fun save(collection: String, id: String?, data: Map<String, Any?>): String {
        val ref = if (id == null) db.collection(collection).document() else db.collection(collection).document(id)
        ref.set(data, SetOptions.merge()).await()
        return ref.id
    }

    suspend fun delete(collection: String, id: String) {
        db.collection(collection).document(id).delete().await()
    }

    /** Status titik = level tertinggi dari peringatan yang belum selesai di titik itu. */
    suspend fun syncSite(siteId: String) {
        val open = db.collection("alerts").whereEqualTo("siteId", siteId).whereEqualTo("resolvedAt", null).get().await()
        val levels = open.documents.map { Level.from(it.get("level")) }
        val ref = db.collection("sites").document(siteId)
        if (!ref.get().await().exists()) return
        ref.update("status", (levels.maxOrNull() ?: Level.GREEN).wire, "updatedAt", Timestamp.now()).await()
    }

    // ------------------------------------------------------------ akun
    fun user(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.email) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun login(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    fun logout() = auth.signOut()
}

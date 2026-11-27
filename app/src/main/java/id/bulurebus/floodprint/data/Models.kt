package id.bulurebus.floodprint.data

// Bentuk data mengikuti CONTRACT.md (sama dengan web).
enum class Level(val wire: String, val label: String) {
    GREEN("green", "Aman"), YELLOW("yellow", "Waspada"), RED("red", "Bahaya");

    companion object {
        fun from(value: Any?) = entries.firstOrNull { it.wire == value } ?: GREEN
    }
}

enum class Cause(val wire: String, val label: String) {
    NORMAL("normal", "Kondisi normal"),
    HIGH_FLOW("high_flow", "Debit air tinggi"),
    BLOCKAGE("blockage", "Saluran tersumbat");

    companion object {
        fun from(value: Any?) = entries.firstOrNull { it.wire == value } ?: NORMAL
    }
}

data class Reading(val h1: Double, val h2: Double, val limit: Double, val etaSeconds: Int? = null)

data class Site(
    val id: String,
    val name: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val status: Level,
    val reading: Reading?,
    val readingAt: Long?,
) {
    val hasLocation get() = lat != 0.0 || lng != 0.0
    /** Belum pernah diukur dan tidak ada peringatan: jangan disebut "Aman". */
    val noData get() = reading == null && status == Level.GREEN
}

data class Alert(
    val id: String,
    val siteId: String,
    val siteName: String,
    val level: Level,
    val cause: Cause,
    val waterLevelCm: Double,
    val limitCm: Double,
    val minutesToOverflow: Int?,
    val message: String,
    val createdAt: Long,
    val resolvedAt: Long?,
) {
    val isOpen get() = resolvedAt == null && level != Level.GREEN
}

data class Post(val id: String, val title: String, val body: String, val imageUrl: String, val url: String, val publishedAt: Long)

data class Source(val label: String, val url: String)

data class Question(val question: String, val options: List<String>, val answer: Int, val explanation: String)

data class Topic(
    val id: String,
    val title: String,
    val summary: String,
    val body: String,
    val order: Int,
    val sources: List<Source>,
    val quiz: List<Question>,
)

data class NewsFilter(
    val keywords: List<String> = listOf("banjir"),
    val hiddenUrls: List<String> = emptyList(),
    val hiddenSources: List<String> = emptyList(),
)

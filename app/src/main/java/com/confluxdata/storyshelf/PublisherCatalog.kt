package com.confluxdata.storyshelf

import org.json.JSONObject
import java.io.InputStream

data class PublisherSnapshot(val version: String = "starter", val sha256: String = "", val source: String = "",
    val stories: List<CatalogStory> = emptyList(), val currentIds: Set<String> = emptySet(),
    val collections: List<CatalogCollection> = emptyList()) {
    val currentStories by lazy {
        val byId = stories.associateBy { it.id }
        collections.flatMap { it.storyIds }.distinct().map { byId.getValue(it) }
    }
}

/** Bundled, verified data only. No network, translation, or model execution. */
object PublisherCatalog {
    const val ASSET = "bookbunny/catalog.json"
    private var installed: PublisherSnapshot? = null
    private val classpath by lazy {
        PublisherCatalog::class.java.classLoader?.getResourceAsStream(ASSET)?.use { parse(read(it)) } ?: PublisherSnapshot()
    }
    val snapshot get() = installed ?: classpath
    val stories get() = snapshot.stories
    val currentStories get() = snapshot.currentStories
    fun initialize(open: () -> InputStream?) { installed = open()?.use { parse(read(it)) } ?: PublisherSnapshot() }
    private fun read(input: InputStream): String {
        val bytes = input.readNBytes(20 * 1024 * 1024 + 1)
        require(bytes.size <= 20 * 1024 * 1024) { "Included catalog is too large." }
        return Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
    }
    internal fun parse(text: String): PublisherSnapshot {
        val root = JSONObject(text)
        require(root.getInt("schemaVersion") == 1)
        val version = root.getString("catalogVersion")
        require(Regex("20\\d{2}\\.(0[1-9]|1[0-2])\\.[1-9]\\d{0,2}").matches(version))
        val sha = root.getString("zipSha256"); require(Regex("[a-f0-9]{64}").matches(sha))
        val source = root.getString("sourceCommit"); require(Regex("[a-f0-9]{40}").matches(source))
        val laneArray = root.getJSONArray("lanes")
        require(laneArray.length() in 1..100)
        val lanes = (0 until laneArray.length()).associate { i ->
            val lane = laneArray.getJSONObject(i); val id = lane.getString("id"); val title = lane.getString("title")
            require(Regex("[a-z0-9-]{1,80}").matches(id) && title.length in 1..100)
            id to title
        }
        require(lanes.size == laneArray.length())
        val array = root.getJSONArray("editions"); require(array.length() in 1..1000)
        val orders = mutableMapOf<String, Int>(); val memberships = mutableMapOf<String, List<String>>()
        val stories = (0 until array.length()).map { i ->
            val d = array.getJSONObject(i); val uuid = d.getString("editionId"); val revision = d.getInt("revision")
            require(Regex("[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}").matches(uuid) && revision in 1..9999)
            require(d.getInt("schemaVersion") == 1)
            val id = "publisher-$uuid-r$revision"
            val language = when (d.getString("language")) {
                "en-IN" -> StoryLanguage.ENGLISH; "hi-IN" -> StoryLanguage.HINDI; "mr-IN" -> StoryLanguage.MARATHI
                else -> throw IllegalArgumentException("Unsupported included story language")
            }
            val ages = d.getJSONArray("ageRange"); require(ages.length() == 2)
            val minimum = ages.getInt(0); val maximum = ages.getInt(1); require(minimum in 0..17 && maximum in minimum..17)
            val title = d.getString("title"); val body = d.getString("body"); val credit = d.getString("credit")
            require(title.length in 1..160 && body.length in 100..32000 && credit.length in 1..2000)
            require(listOf(title, body, credit).none { s -> s.any { it.code < 32 && it !in "\n\r\t" } })
            val membership = d.getJSONArray("lanes"); require(membership.length() in 1..5)
            val ids = (0 until membership.length()).map { membership.getString(it) }
            require(ids.distinct().size == ids.size && ids.all { it in lanes })
            memberships[id] = ids; orders[id] = d.getInt("order").also { require(it in 1..1000) }
            val edition = CatalogEdition(title, body)
            CatalogStory(id, art(ids.first()), minimum, credit, null,
                if (language == StoryLanguage.ENGLISH) edition else null,
                if (language == StoryLanguage.MARATHI) edition else null,
                hindi = if (language == StoryLanguage.HINDI) edition else null, maximumAge = maximum)
        }
        require(stories.map { it.id }.distinct().size == stories.size)
        val currentArray = root.getJSONArray("current")
        val current = (0 until currentArray.length()).map { "publisher-" + currentArray.getString(it).replace(":r", "-r") }.toSet()
        require(current.size == currentArray.length() && current.isNotEmpty() && current.all { id -> stories.any { it.id == id } })
        val collections = lanes.mapNotNull { (lane, title) ->
            val ids = stories.filter { it.id in current && lane in memberships.getValue(it.id) }
                .sortedWith(compareBy<CatalogStory> { orders.getValue(it.id) }.thenBy { it.id }).map { it.id }
            if (ids.isEmpty()) null else CatalogCollection(if (lane == "ramayana") "ramayana-series-v1" else "publisher-$lane",
                if (lane == "ramayana") "$title · ${ids.size} stories" else title,
                "Included stories · Read or listen in order", art(lane), ids)
        }
        return PublisherSnapshot(version, sha, source, stories, current, collections)
    }
    private fun art(lane: String) = if (lane in setOf("ramayana", "mahabharata", "hanuman", "ganapati")) lane else "crow"
}

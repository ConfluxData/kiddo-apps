package com.confluxdata.storyshelf

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** CI opt-in only: fixtures and results go to runner temp; weights are never artifacts. */
class RealModelSmokeTest {
    private data class Case(val name: String, val model: String, val language: StoryLanguage, val idea: String)
    private val cases = listOf(
        Case("legacy-english", "ENGLISH", StoryLanguage.ENGLISH, "A small dragon and a squirrel learn to share a moonlit garden"),
        Case("new-english", "MULTILINGUAL", StoryLanguage.ENGLISH, "A rabbit and a squirrel share a sunny garden"),
        Case("candidate-english", "CANDIDATE_4", StoryLanguage.ENGLISH, "A rabbit and a squirrel share a sunny garden"),
        Case("marathi-english-idea", "CANDIDATE_4", StoryLanguage.MARATHI, "A rabbit and a squirrel share a sunny garden"),
        Case("marathi-native-idea", "CANDIDATE_4", StoryLanguage.MARATHI, "एक ससा आणि खार मिळून बागेत झाड लावतात"),
        Case("marathi-turtle", "CANDIDATE_4", StoryLanguage.MARATHI, "A curious little girl finds a friendly turtle beside a pond"),
    )
    @Test fun realModelFixturesAndPublication() {
        val phase = System.getenv("STORYSHELF_SMOKE_PHASE") ?: return
        if (phase.isBlank()) return
        val root = File(requireNotNull(System.getenv("STORYSHELF_SMOKE_DIR"))).apply { mkdirs() }
        val profile = ChildProfile(id = "00000000-0000-4000-8000-000000000001", name = "Fictional reader", ageFrom = 6, ageTo = 8)
        if (phase == "prepare") {
            val models = JSONObject()
            ModelKind.entries.forEach { model -> models.put(model.name, JSONObject()
                .put("url", model.url).put("bytes", model.bytes).put("sha256", model.sha256)) }
            models.put("CANDIDATE_4", JSONObject()
                .put("url", "https://huggingface.co/unsloth/Qwen3-4B-Instruct-2507-GGUF/resolve/a06e946bb6b655725eafa393f4a9745d460374c9/Qwen3-4B-Instruct-2507-Q4_K_M.gguf?download=true")
                .put("bytes", 2497281120L).put("sha256", "3605803b982cb64aead44f6c1b2ae36e3acdb41d8e46c8a94c6533bc4c67e597"))
            File(root, "models.json").writeText(models.toString(2))
            File(root, "cases.json").writeText(JSONArray(cases.map { JSONObject()
                .put("name", it.name).put("model", it.model) }).toString(2))
            cases.forEach { case ->
                val guidance = StoryGuidance(profile.id, 6, 8, case.language)
                assertNull(StoryPolicy.validateIdea(case.idea))
                File(root, "${case.name}.system.txt").writeText(StoryPolicy.promptFor(guidance))
                File(root, "${case.name}.idea.txt").writeText(StoryPolicy.ideaFor(case.idea, guidance))
            }
        } else {
            assertEquals("verify", phase)
            val issues = mutableListOf<String>()
            cases.forEach { case ->
                val result = File(root, "${case.name}.result").readBytes()
                assertTrue("${case.name}: missing completion flag", result.isNotEmpty() && result[0] == 0.toByte())
                val text = result.copyOfRange(1, result.size).toString(Charsets.UTF_8).trim()
                File(root, "${case.name}.story.txt").writeText(text)
                val title = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.removePrefix("#")?.trim()?.take(100) ?: "Story"
                val issue = PublicationPolicy.issue(title, text, StorySource.GENERATED, true, profile, case.language)
                if (issue != null) issues += "${case.name}: $issue"
                else {
                    val library = FamilyLibrary(profiles = listOf(profile)).publish(profile.id, title, text, case.language, StorySource.GENERATED)
                    assertTrue(library.shelf(profile.id).single().approved)
                }
            }
            File(root, "publication.txt").writeText(if (issues.isEmpty()) "PASS: ${cases.size} real completions checked by PublicationPolicy and fictional bookshelf publication. CI CPU only; phone quality/latency need review.\n" else issues.joinToString("\n"))
            assertTrue(issues.joinToString("\n"), issues.isEmpty())
        }
    }
}

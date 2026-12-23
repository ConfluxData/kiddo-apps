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
        Case("candidate-english", "CANDIDATE_2", StoryLanguage.ENGLISH, "A rabbit and a squirrel share a sunny garden"),
        Case("marathi-english-idea", "CANDIDATE_2", StoryLanguage.MARATHI, "A rabbit and a squirrel share a sunny garden"),
        Case("marathi-native-idea", "CANDIDATE_2", StoryLanguage.MARATHI, "एक ससा आणि खार मिळून बागेत झाड लावतात"),
        Case("marathi-turtle", "CANDIDATE_2", StoryLanguage.MARATHI, "A curious little girl finds a friendly turtle beside a pond"),
        Case("small-marathi-english", "CANDIDATE_08", StoryLanguage.MARATHI, "A rabbit and a squirrel share a sunny garden"),
        Case("small-marathi-native", "CANDIDATE_08", StoryLanguage.MARATHI, "एक ससा आणि खार मिळून बागेत झाड लावतात"),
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
            models.put("CANDIDATE_2", JSONObject()
                .put("url", "https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/f6d5376be1edb4d416d56da11e5397a961aca8ae/Qwen3.5-2B-Q4_K_M.gguf?download=true")
                .put("bytes", 1280835840L).put("sha256", "aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223"))
            models.put("CANDIDATE_08", JSONObject()
                .put("url", "https://huggingface.co/unsloth/Qwen3.5-0.8B-GGUF/resolve/6ab461498e2023f6e3c1baea90a8f0fe38ab64d0/Qwen3.5-0.8B-Q4_K_M.gguf?download=true")
                .put("bytes", 532517120L).put("sha256", "bd258782e35f7f458f8aced1adc053e6e92e89bc735ba3be89d38a06121dc517"))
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
                val file = File(root, "${case.name}.result")
                if (!file.isFile) { issues += "${case.name}: native generation failed; see stats"; return@forEach }
                val result = file.readBytes()
                if (result.isEmpty()) { issues += "${case.name}: empty native result"; return@forEach }
                val complete = result[0] == 0.toByte()
                val text = result.copyOfRange(1, result.size).toString(Charsets.UTF_8).trim()
                File(root, "${case.name}.story.txt").writeText(text)
                val title = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.removePrefix("#")?.trim()?.take(100) ?: "Story"
                val issue = PublicationPolicy.issue(title, text, StorySource.GENERATED, complete, profile, case.language)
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

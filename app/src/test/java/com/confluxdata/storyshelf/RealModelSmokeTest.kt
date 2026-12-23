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
    )
    @Test fun realModelFixturesAndPublication() {
        val phase = System.getenv("STORYSHELF_SMOKE_PHASE") ?: return
        if (phase.isBlank()) return
        val root = File(requireNotNull(System.getenv("STORYSHELF_SMOKE_DIR"))).apply { mkdirs() }
        val profile = ChildProfile(id = "00000000-0000-4000-8000-000000000001", name = "Fictional reader", ageFrom = 6, ageTo = 8)
        if (phase == "prepare") {
            val models = JSONObject()
            models.put("ENGLISH", JSONObject().put("url", ModelDownloadPolicy.URL)
                .put("bytes", ModelSpec.BYTES).put("sha256", ModelSpec.SHA256))
            File(root, "models.json").writeText(models.toString(2))
            File(root, "cases.json").writeText(JSONArray(cases.map { JSONObject()
                .put("name", it.name).put("model", it.model) }).toString(2))
            cases.forEach { case ->
                val guidance = StoryGuidance(profile.id, 6, 8, case.language)
                assertNull(StoryPolicy.validateIdea(case.idea))
                File(root, "${case.name}.system.txt").writeText(StoryPolicy.promptFor(guidance))
                File(root, "${case.name}.idea.txt").writeText(case.idea.trim())
            }
        } else {
            assertEquals("verify", phase)
            val issues = mutableListOf<String>()
            cases.forEach { case ->
                val file = File(root, "${case.name}.result")
                if (!file.isFile) { issues += "${case.name}: native generation failed; see stats"; return@forEach }
                val result = file.readBytes()
                if (result.isEmpty()) { issues += "${case.name}: empty native result"; return@forEach }
                val decoded = runCatching { NativeStoryOutput.decode(result) }.getOrElse {
                    issues += "${case.name}: ${it.message}"; return@forEach
                }
                val complete = decoded.complete
                val text = decoded.text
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

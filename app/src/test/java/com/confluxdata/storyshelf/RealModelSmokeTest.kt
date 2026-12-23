package com.confluxdata.storyshelf

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** CI opt-in only: fixtures and results go to runner temp; weights are never artifacts. */
class RealModelSmokeTest {
    private data class Case(val name: String, val model: ModelKind, val language: StoryLanguage, val idea: String)
    private val cases = listOf(
        Case("legacy-english", ModelKind.ENGLISH, StoryLanguage.ENGLISH, "A rabbit and a squirrel share a sunny garden"),
        Case("new-english", ModelKind.MULTILINGUAL, StoryLanguage.ENGLISH, "A rabbit and a squirrel share a sunny garden"),
        Case("marathi-english-idea", ModelKind.MULTILINGUAL, StoryLanguage.MARATHI, "A rabbit and a squirrel share a sunny garden"),
        Case("marathi-native-idea", ModelKind.MULTILINGUAL, StoryLanguage.MARATHI, "एक ससा आणि खार मिळून बागेत झाड लावतात"),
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
            File(root, "models.json").writeText(models.toString(2))
            File(root, "cases.json").writeText(JSONArray(cases.map { JSONObject()
                .put("name", it.name).put("model", it.model.name) }).toString(2))
            cases.forEach { case ->
                val guidance = StoryGuidance(profile.id, 6, 8, case.language)
                assertNull(StoryPolicy.validateIdea(case.idea))
                File(root, "${case.name}.system.txt").writeText(StoryPolicy.promptFor(guidance))
                File(root, "${case.name}.idea.txt").writeText(case.idea)
            }
        } else {
            assertEquals("verify", phase)
            cases.forEach { case ->
                val result = File(root, "${case.name}.result").readBytes()
                assertTrue("${case.name}: missing completion flag", result.isNotEmpty() && result[0] == 0.toByte())
                val text = result.copyOfRange(1, result.size).toString(Charsets.UTF_8).trim()
                File(root, "${case.name}.story.txt").writeText(text)
                val issue = PublicationPolicy.issue("Story", text, StorySource.GENERATED, true, profile, case.language)
                assertNull("${case.name}: $issue", issue)
                val library = FamilyLibrary(profiles = listOf(profile)).publish(profile.id, "Story", text, case.language, StorySource.GENERATED)
                assertTrue(library.shelf(profile.id).single().approved)
            }
            File(root, "publication.txt").writeText("PASS: four real completions checked by PublicationPolicy and published to a fictional library. CI CPU only; phone latency and language quality need human review.\n")
        }
    }
}

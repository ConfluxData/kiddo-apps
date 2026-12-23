package com.confluxdata.storyshelf

import android.net.ConnectivityManager
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Fresh CI emulator and fictional data only. Physical phone tests remain separate. */
@RunWith(AndroidJUnit4::class)
class MarathiOfflineTest {
    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)).use { it.readBytes().toString(Charsets.UTF_8) }

    @Test(timeout = 900_000) fun generatesTranslatesAndReloadsWithNetworkDisabled() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val translations = MarathiTranslation(context)
        assertFalse(translations.enabled)
        translations.enableAndDownload()
        assertTrue(translations.ready)

        val models = ModelStore(context)
        val input = ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation()
            .uiAutomation.executeShellCommand("cat /data/local/tmp/storyshelf-test-model.gguf"))
        input.use { VerifiedModelWriter(models.file).install(it) }
        assertTrue(models.reuseSavedModel())

        shell("cmd connectivity airplane-mode enable")
        shell("svc wifi disable"); shell("svc data disable")
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        withTimeout(20_000) { while (connectivity.activeNetwork != null) delay(200) }
        assertNull("Offline verification requires no active network", connectivity.activeNetwork)

        val generator = LocalStoryGenerator(models, translations)
        try {
            assertTrue(MarathiTranslation(context).refresh()) // existing pack only; no download call
            val english = "A rabbit and a squirrel were friends. They planted a tree together in the garden. The rabbit brought water, and the squirrel shared seeds. They helped each other every day. Soon, the tree grew green leaves. Both friends were happy and smiled."
            val direct = translations.translate(english)
            File(context.filesDir, "translation-smoke.json").writeText(JSONObject().put("offline", true)
                .put("fixedEnglish", english).put("fixedMarathi", direct).toString(2))
            val profile = ChildProfile(name = "Fictional reader", ageFrom = 6, ageTo = 8)
            var library = FamilyLibrary(profiles = listOf(profile))
            val results = JSONArray()
            for (idea in listOf("A small dragon and a squirrel learn to share a moonlit garden", "एक ससा आणि खार मिळून बागेत झाड लावतात")) {
                generator.prepare()
                val draft = generator.generate(idea, 4096, StoryGuidance(profile.id, 6, 8, StoryLanguage.MARATHI))
                assertTrue(draft.complete); assertTrue(draft.machineTranslated)
                assertNull(PublicationPolicy.issue("गोष्ट", draft.text, StorySource.GENERATED, true, profile, StoryLanguage.MARATHI))
                val title = draft.text.lineSequence().first { it.isNotBlank() }.removePrefix("#").trim().take(100)
                library = library.publish(profile.id, title, draft.text, StoryLanguage.MARATHI, StorySource.GENERATED,
                    id = draft.id, machineTranslated = draft.machineTranslated)
                LibraryStore(context).write(library)
                val reloaded = LibraryStore(context).read().stories.first { it.id == draft.id }
                assertTrue(reloaded.machineTranslated); assertTrue(reloaded.approved)
                assertEquals(StoryLanguage.MARATHI, reloaded.language); assertEquals(draft.text, reloaded.text)
                results.put(JSONObject().put("idea", idea).put("story", draft.text).put("elapsedMs", draft.elapsedMs)
                    .put("englishDraftTokens", generator.progress().tokens))
            }
            assertEquals(2, LibraryStore(context).read().shelf(profile.id).size)
            File(context.filesDir, "translation-smoke.json").writeText(JSONObject().put("offline", true)
                .put("fixedEnglish", english).put("fixedMarathi", direct).put("stories", results).toString(2))
        } finally {
            generator.cancel(); generator.close()
            shell("cmd connectivity airplane-mode disable"); shell("svc wifi enable"); shell("svc data enable")
        }
    }
}

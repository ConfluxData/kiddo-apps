package com.confluxdata.storyshelf

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.ConnectivityManager
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Real Compose UI, offline CI emulator, fictional profiles only. No model, speech pack or API setup. */
@RunWith(AndroidJUnit4::class)
class BookBunnyUiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private fun nodes(): List<AccessibilityNodeInfo> {
        val root = instrumentation.uiAutomation.rootInActiveWindow ?: return emptyList()
        fun walk(node: AccessibilityNodeInfo): List<AccessibilityNodeInfo> = listOf(node) +
            (0 until node.childCount).flatMap { node.getChild(it)?.let(::walk).orEmpty() }
        return walk(root)
    }
    private fun waitFor(description: String, check: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + 15_000
        while (SystemClock.uptimeMillis() < end) {
            if (check()) return
            SystemClock.sleep(100)
        }
        screenshot("failure")
        File(context.filesDir, "bookbunny-ui/failure-tree.txt").writeText(nodes().joinToString("\n") { node ->
            val bounds = Rect().also(node::getBoundsInScreen)
            "text=${node.text} description=${node.contentDescription} visible=${node.isVisibleToUser} " +
                "clickable=${node.isClickable} scrollable=${node.isScrollable} bounds=$bounds actions=${node.actionList}"
        })
        error("UI timeout: $description. Visible: ${nodes().mapNotNull { it.text }.joinToString(" | ")}")
    }
    private fun visible(text: String) = nodes().any { it.text?.toString() == text }
    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
    private fun settle() { instrumentation.waitForIdleSync(); SystemClock.sleep(250) }
    private fun back() { settle(); shell("input keyevent 4"); settle() }
    private fun scrollDown() {
        // Target the tall vertical viewport, rather than a horizontal story row
        // under the centre-screen swipe. Short swipes there can be consumed.
        val viewport = nodes().filter { it.isScrollable && it.isVisibleToUser }
            .maxByOrNull { node -> Rect().also(node::getBoundsInScreen).height() }
        if (viewport?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) == true) {
            // Main-thread idle alone does not wait for accessibility scroll animation.
            instrumentation.uiAutomation.waitForIdle(750, 5_000)
            settle()
            return
        }
        val bounds = Rect()
        instrumentation.uiAutomation.rootInActiveWindow?.getBoundsInScreen(bounds)
        if (bounds.isEmpty) return
        val x = bounds.left + 20 // Inside the vertical viewport's margin, outside story cards.
        val from = bounds.top + (bounds.height() * .72).toInt()
        val to = bounds.top + (bounds.height() * .60).toInt()
        shell("input swipe $x $from $x $to 900")
        SystemClock.sleep(500)
    }
    private fun reveal(text: String) {
        settle()
        waitFor("show $text") { if (visible(text)) true else { scrollDown(); false } }
    }
    private fun click(text: String, occurrence: Int = 0) {
        settle()
        waitFor("click $text") {
            var node = nodes().filter { it.text?.toString() == text || it.contentDescription?.toString() == text }.getOrNull(occurrence)
                ?: run { scrollDown(); return@waitFor false }
            if (!node.isVisibleToUser) { scrollDown(); return@waitFor false }
            repeat(8) {
                if (node.isClickable && node.isEnabled && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return@waitFor true
                node = node.parent ?: return@waitFor false
            }
            false
        }
    }
    private fun openCollection(title: String) {
        settle()
        // Compose's merged button description can be absent after an offscreen lane
        // enters the accessibility tree. Tap the visible See all beside its heading.
        waitFor("open $title collection") {
            val current = nodes()
            val viewportBounds = current.filter { it.isScrollable && it.isVisibleToUser }
                .map { node -> Rect().also(node::getBoundsInScreen) }.maxByOrNull { it.height() }
                ?: Rect().also { instrumentation.uiAutomation.rootInActiveWindow?.getBoundsInScreen(it) }
            val heading = current.firstOrNull { it.text?.toString() == title && it.isVisibleToUser }
            val headingBounds = Rect().also { heading?.getBoundsInScreen(it) }
            val target = current.firstOrNull { node ->
                val bounds = Rect().also(node::getBoundsInScreen)
                (node.contentDescription?.toString() == "Open $title collection" ||
                    (node.text?.toString() == "See all ›" && !headingBounds.isEmpty && bounds.centerY() in (headingBounds.top - 50)..(headingBounds.bottom + 100))) && node.isVisibleToUser &&
                    !bounds.isEmpty &&
                    viewportBounds.contains(bounds.centerX(), bounds.centerY()) &&
                    bounds.height() > 0
            }
            if (target == null) { scrollDown(); false } else {
                var actionNode: AccessibilityNodeInfo = requireNotNull(target)
                repeat(8) {
                    if (actionNode.isClickable && actionNode.isEnabled &&
                        actionNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return@waitFor true
                    actionNode = actionNode.parent ?: return@repeat
                }
                instrumentation.uiAutomation.waitForIdle(750, 5_000)
                target.refresh()
                val bounds = Rect().also(target::getBoundsInScreen)
                shell("input tap ${bounds.centerX()} ${bounds.centerY()}")
                true
            }
        }
        waitFor("opened $title collection") { visible(title) && visible("Play all stories") }
    }
    private fun screenshot(name: String) {
        instrumentation.waitForIdleSync()
        val file = File(context.filesDir, "bookbunny-ui/$name.png").apply { parentFile?.mkdirs() }
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: error("Screenshot unavailable")
        file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }
    private fun launch(): Activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    private fun finish(activity: Activity) { instrumentation.runOnMainSync { activity.finish() }; instrumentation.waitForIdleSync() }

    @Test(timeout = 180_000) fun freshCatalogBilingualReaderAndSavedProgressWorkWithoutModelSetup() {
        assertNull("The UI check must run offline", context.getSystemService(ConnectivityManager::class.java).activeNetwork)
        LibraryStore(context).write(FamilyLibrary())
        var activity = launch()
        waitFor("fresh populated bookshelf") { visible("A world of stories") && visible("Start listening") }
        screenshot("01-fresh-bookshelf")
        click("Start listening")
        waitFor("profile setup on first listen") { visible("Add a profile") }
        click("Cancel")
        finish(activity)

        var library = FamilyLibrary().saveProfile(null, "Fictional Mira", 0, 6, 8).saveProfile(null, "Fictional Tara", 1, 1, 3)
        val first = library.profiles[0].id
        library = library.publish(first, "My lantern", "A little fox brought a warm lantern into the garden. Together with her friends she followed the path and found her way home.", StoryLanguage.ENGLISH, StorySource.PASTED)
        val personal = library.stories.single()
        LibraryStore(context).write(library)
        activity = launch()
        waitFor("profile library") { visible("Hello, Fictional Mira") }
        screenshot("02-bookshelf")
        openCollection("Ramayana")
        reveal("Play all stories")
        screenshot("03-collection")
        click("1. Rama and the Great Bow")
        reveal("Read story")
        waitFor("story detail") { visible("Read story") && visible("Listen") }
        screenshot("04-story")
        click("Read story")
        waitFor("reader") { visible("Aa") && visible("Next page") }
        screenshot("05-reader")
        click("Next page")
        waitFor("persisted page position") { LibraryStore(context).read().stories.any { it.catalogId == "rama-bow" && it.position > 0 } }
        val position = LibraryStore(context).read().stories.first { it.catalogId == "rama-bow" }.position
        click("Aa")
        waitFor("reading settings") { visible("Reading appearance") }
        screenshot("06-reader-settings")
        click("Done"); back()
        reveal("On your bookshelf")
        click("Read story")
        waitFor("resumed reader") { visible("Aa") }
        assertEquals(position, LibraryStore(context).read().stories.first { it.catalogId == "rama-bow" }.position)
        back(); back()
        waitFor("collection language") { visible("मराठी") }
        click("मराठी")
        click("1. राम आणि मोठे धनुष्य")
        click("Read story")
        waitFor("Marathi reader") { visible("राम आणि मोठे धनुष्य") && visible("Aa") }
        screenshot("07-marathi-reader")
        click("Bookshelf")
        waitFor("bookshelf destinations") { visible("Explore stories") && visible("My saved stories") }
        click("My saved stories")
        waitFor("saved shelf") { visible("Fictional Mira's bookshelf") }
        screenshot("08-saved-bookshelf")
        val saved = LibraryStore(context).read()
        assertEquals(personal, saved.stories.first { it.id == personal.id })
        assertEquals(2, saved.stories.count { it.source == StorySource.BUNDLED })
        assertTrue(saved.shelf(saved.profiles[1].id).isEmpty())
        assertTrue(saved.stories.all { it.approved && it.complete })
        finish(activity)
        shell("wm size 640x1280") // 320 dp at the same density; main flow used 410 dp.
        activity = launch()
        waitFor("compact bookshelf reopen") { visible("Hello, Fictional Mira") }
        settle()
        screenshot("09-compact-bookshelf")
        assertEquals(StoryLanguage.MARATHI, LibraryStore(context).read().catalogLanguage)
        finish(activity)
    }
    @Test(timeout = 60_000) fun libraryReadersDoNotInterruptAtomicProgressWrites() {
        var library = FamilyLibrary().saveProfile(null, "Fictional reader", 0, 6, 10)
        val profile = library.profiles.single().id
        library = BundledCatalog.save(library, profile, listOf("rama-long-bow-v1"), StoryLanguage.ENGLISH)
        val id = library.stories.single().id
        LibraryStore(context).write(library)
        val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
        try {
            val fixture = library
            val writer = executor.submit { repeat(30) { LibraryStore(context).write(fixture.progress(id, it + 1)) } }
            repeat(200) {
                val copy = LibraryStore(context).read().stories.single()
                assertEquals(id, copy.id)
                assertTrue(copy.position in 0..30)
            }
            writer.get(20, java.util.concurrent.TimeUnit.SECONDS)
            assertEquals(30, LibraryStore(context).read().stories.single().position)
        } finally { executor.shutdownNow() }
    }
    @Test(timeout = 180_000) fun privateUpdatesPageShowsInstalledVersionsWithoutNetwork() {
        assertNull(context.getSystemService(ConnectivityManager::class.java).activeNetwork)
        val library = FamilyLibrary().saveProfile(null, "Fictional Mira", 0, 6, 10)
        LibraryStore(context).write(library)
        val activity = launch()
        waitFor("reader profile") { visible("Hello, Fictional Mira") }
        click("Settings")
        click("App & story updates")
        waitFor("private update page") { visible("Open private updates") && visible("Included stories: ${PublisherCatalog.snapshot.version}") }
        screenshot("16-private-updates")
        assertEquals(library, LibraryStore(context).read())
        assertNull(context.getSystemService(ConnectivityManager::class.java).activeNetwork)
        finish(activity)
    }
    @Test(timeout = 180_000) fun privateRamayanaSeriesSavesAndReadsOfflineInMarathi() {
        org.junit.Assume.assumeTrue(PublisherCatalog.currentStories.isNotEmpty())
        assertNull("The UI check must run offline", context.getSystemService(ConnectivityManager::class.java).activeNetwork)
        shell("wm size 820x1800")
        var library = FamilyLibrary().saveProfile(null, "Fictional Mira", 0, 5, 10)
        val profile = library.profiles.single().id
        library = BundledCatalog.saveCollection(library, profile, "ramayana", StoryLanguage.MARATHI)
            .copy(catalogLanguage = StoryLanguage.MARATHI)
        val old = library.stories.toList()
        LibraryStore(context).write(library)
        val activity = launch()
        waitFor("Marathi bookshelf") { visible("Hello, Fictional Mira") }
        openCollection("Ramayana · 21 stories")
        reveal("Save collection")
        screenshot("13-marathi-series")
        click("Save collection")
        waitFor("all 21 saved") { LibraryStore(context).read().stories.count { it.catalogId?.startsWith("publisher-") == true } == 21 }
        click("English")
        waitFor("explicit Marathi-only collection") { visible("These stories are currently available in Marathi only. Choose Marathi above to read or listen.") }
        click("मराठी")
        waitFor("confirmed Marathi selection") {
            LibraryStore(context).read().catalogLanguage == StoryLanguage.MARATHI &&
                visible("21 for this profile · ${StoryLanguage.MARATHI.label}")
        }
        val first = PublisherCatalog.currentStories.first()
        click("1. ${first.edition(StoryLanguage.MARATHI).title}")
        reveal("Read story")
        click("Read story")
        waitFor("Marathi reader") { visible(first.edition(StoryLanguage.MARATHI).title) && visible("Next page") }
        screenshot("14-marathi-series-reader")
        click("Next page")
        waitFor("Marathi saved progress") { LibraryStore(context).read().stories.any { it.catalogId == first.id && it.position > 0 } }
        val saved = LibraryStore(context).read()
        old.forEach { story -> assertEquals(story, saved.stories.first { it.id == story.id }) }
        assertTrue(saved.stories.filter { it.catalogId?.startsWith("publisher-") == true }.all { it.language == StoryLanguage.MARATHI })
        finish(activity)
    }
    @Test(timeout = 180_000) fun longRamayanaPilotsAreReadableAndExplicitlyEnglishOnly() {
        assertNull("The UI check must run offline", context.getSystemService(ConnectivityManager::class.java).activeNetwork)
        shell("wm size 820x1800")
        var library = FamilyLibrary().saveProfile(null, "Fictional Mira", 0, 6, 10)
        val profile = library.profiles.single().id
        library = BundledCatalog.saveCollection(library, profile, "ramayana", StoryLanguage.MARATHI)
        library = library.progress(library.stories.first().id, 10)
        val old = library.stories.toList()
        LibraryStore(context).write(library)
        val activity = launch()
        waitFor("long Ramayana collection") { visible("Hello, Fictional Mira") }
        openCollection("Ramayana · Longer stories")
        reveal("Play all stories")
        screenshot("10-long-collection")
        click("मराठी")
        waitFor("explicit English-only edition") { visible("These stories are currently available in English only. Choose English above to read or listen.") }
        assertFalse(visible("1. Sita and the Great Bow"))
        click("English")
        click("1. Sita and the Great Bow")
        reveal("Read story")
        waitFor("long story duration and detail") { visible("About 4–5 minutes at 1×. Length varies with the installed voice.") }
        screenshot("11-long-story")
        click("Read story")
        waitFor("long reader") { visible("Sita and the Great Bow") && visible("Next page") }
        screenshot("12-long-reader")
        click("Next page")
        waitFor("long reader progress") { LibraryStore(context).read().stories.any { it.catalogId == "rama-long-bow-v1" && it.position > 0 } }
        val saved = LibraryStore(context).read()
        old.forEach { story -> assertEquals(story, saved.stories.first { it.id == story.id }) }
        assertEquals(1, saved.stories.count { it.catalogId == "rama-long-bow-v1" })
        assertTrue(saved.stories.filter { it.catalogId?.startsWith("rama-long-") == true }.all { it.language == StoryLanguage.ENGLISH })
        finish(activity)
    }
}

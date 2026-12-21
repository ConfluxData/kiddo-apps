package com.confluxdata.storyshelf

import org.junit.Assert.*
import org.junit.Test

class FamilyLibraryTest {
    private val text = "The little fox carried a lantern through the garden. She shared its warm light with a lost dragon, and together they found their way home."
    private fun library() = FamilyLibrary().addProfile("Mira", 0).addProfile("Arun", 1)
    @Test fun profileCapAppliesToCreationAndRestoredState() {
        val three = library().addProfile("Tara", 2)
        assertThrows(IllegalArgumentException::class.java) { three.addProfile("Fourth", 0) }
        assertThrows(IllegalArgumentException::class.java) {
            three.copy(profiles = three.profiles + ChildProfile(name = "Fourth")).checked()
        }
    }
    @Test fun draftNeverAppearsUntilApprovedAndProfilesAreIsolated() {
        val base = library()
        val pending = base.saveDraft(base.profiles[0].id, "The lantern", text, true)
        val story = pending.stories.single()
        assertTrue(pending.shelf(base.profiles[0].id).isEmpty())
        val approved = pending.approve(story.id)
        assertEquals(listOf(story.id), approved.shelf(base.profiles[0].id).map { it.id })
        assertTrue(approved.shelf(base.profiles[1].id).isEmpty())
    }
    @Test fun unfinishedCannotBeApprovedOrRestoredAsApproved() {
        val base = library()
        val pending = base.saveDraft(base.profiles[0].id, "The lantern", text, false)
        assertThrows(IllegalArgumentException::class.java) { pending.approve(pending.stories.single().id) }
        assertThrows(IllegalArgumentException::class.java) {
            pending.copy(stories = pending.stories.map { it.copy(approved = true) }).checked()
        }
    }
    @Test fun editInvalidatesApprovalAndProgressWhilePreservingIdentity() {
        val base = library()
        val pending = base.saveDraft(base.profiles[0].id, "The lantern", text, true)
        val id = pending.stories.single().id
        val approved = pending.approve(id).progress(id, 50)
        val edited = approved.edit(id, "A new title", text + " Everyone smiled.")
        assertTrue(edited.shelf(base.profiles[0].id).isEmpty())
        assertEquals(id, edited.stories.single().id)
        assertEquals(2, edited.stories.single().revision)
        assertEquals(0, edited.stories.single().position)
    }
    @Test fun unsafeAndEmptyDraftsAreHeldAtApproval() {
        val base = library()
        listOf("Too short", text + " weapon").forEach { body ->
            val pending = base.saveDraft(base.profiles[0].id, "The lantern", body, true)
            assertThrows(IllegalArgumentException::class.java) { pending.approve(pending.stories.single().id) }
        }
    }
    @Test fun progressIsBoundedAndDeleteRemovesResume() {
        val base = library()
        val pending = base.saveDraft(base.profiles[0].id, "The lantern", text, true)
        val id = pending.stories.single().id
        assertEquals(0, pending.progress(id, 60).stories.single().position)
        val approved = pending.approve(id)
        assertEquals(text.length, approved.progress(id, Int.MAX_VALUE).stories.single().position)
        assertEquals(0, approved.progress(id, -100).stories.single().position)
        assertTrue(approved.delete(id).stories.isEmpty())
    }
    @Test fun unsafeTitleIsAlsoHeldAtApproval() {
        val base = library()
        val pending = base.saveDraft(base.profiles[0].id, "A weapon", text, true)
        assertThrows(IllegalArgumentException::class.java) { pending.approve(pending.stories.single().id) }
    }
    @Test fun orphanStoriesAndDuplicateIdsFailClosed() {
        val base = library()
        val pending = base.saveDraft(base.profiles[0].id, "The lantern", text, true)
        assertThrows(IllegalArgumentException::class.java) { pending.copy(profiles = emptyList()).checked() }
        assertThrows(IllegalArgumentException::class.java) { pending.copy(stories = pending.stories + pending.stories).checked() }
    }
}

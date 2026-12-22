package com.confluxdata.storyshelf

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DriveSnapshotTest {
    private val text = "The little fox shared a warm lantern with her friend. Together they walked through the peaceful garden and found their way home before bedtime."
    private fun sample(): DriveSnapshot {
        var library = FamilyLibrary().saveProfile(null, "Mira", 0, 6, 8)
        val profile = library.profiles.single().id
        library = library.publish(profile, "Lantern", text, StoryLanguage.ENGLISH, StorySource.PASTED)
            .createGroup(profile, "Bedtime", GroupKind.PLAYLIST)
        library = library.addToGroup(library.groups.single().id, library.stories.single().id)
        val group = library.groups.single()
        return DriveSnapshot(library.copy(readerFont = "Simple sans serif", readerSpacing = "Roomy"), TokenSize.SMALL,
            listOf(ListeningResume(group.id, group.entries.single().id, 2, 4000)))
    }
    @Test fun roundTripPreservesLibraryOrdinarySettingsAndStableListeningResume() {
        val snapshot = sample()
        assertEquals(snapshot, DriveSnapshotCodec.decode(DriveSnapshotCodec.encode(snapshot)))
        assertEquals(DriveSnapshotCodec.fingerprint(snapshot), DriveSnapshotCodec.fingerprint(snapshot.copy()))
    }
    @Test fun serializationAllowlistDropsUnknownCredentialAndDeviceFields() {
        val root = JSONObject(String(DriveSnapshotCodec.encode(sample())))
        root.put("accessToken", "must-not-round-trip").put("folder-uri", "content://private")
        root.getJSONObject("library").put("parentPin", "must-not-round-trip")
        val encoded = String(DriveSnapshotCodec.encode(DriveSnapshotCodec.decode(root.toString().toByteArray())))
        assertFalse(encoded.contains("accessToken")); assertFalse(encoded.contains("folder-uri")); assertFalse(encoded.contains("parentPin"))
        assertFalse(encoded.contains("content://private"))
    }
    @Test fun moreThanThreeProfilesCannotBeRestored() {
        val root = JSONObject(String(DriveSnapshotCodec.encode(sample())))
        val profiles = root.getJSONObject("library").getJSONArray("profiles")
        repeat(3) { profiles.put(JSONObject().put("id", java.util.UUID.randomUUID().toString())
            .put("name", "Extra").put("avatar", 0).put("ageFrom", 4).put("ageTo", 6)) }
        assertThrows(IllegalArgumentException::class.java) { DriveSnapshotCodec.decode(root.toString().toByteArray()) }
    }
    @Test fun unknownSchemasTokenValuesAndInvalidIdsFailBeforeReplacement() {
        for ((field, value) in listOf("snapshotSchema" to 99, "tokenSize" to "unbounded")) {
            val root = JSONObject(String(DriveSnapshotCodec.encode(sample()))).put(field, value)
            assertThrows(RuntimeException::class.java) { DriveSnapshotCodec.decode(root.toString().toByteArray()) }
        }
        val root = JSONObject(String(DriveSnapshotCodec.encode(sample())))
        root.getJSONObject("library").getJSONArray("profiles").getJSONObject(0).put("id", "not-a-uuid")
        assertThrows(IllegalArgumentException::class.java) { DriveSnapshotCodec.decode(root.toString().toByteArray()) }
    }
    @Test fun oversizedAndInvalidListeningProgressIsRejected() {
        val base = sample()
        assertThrows(IllegalArgumentException::class.java) { DriveSnapshotCodec.decode(ByteArray(DriveSnapshotCodec.MAX_BYTES + 1)) }
        assertThrows(IllegalArgumentException::class.java) { DriveSnapshotCodec.encode(base.copy(listening = listOf(base.listening.single().copy(positionMs = -1)))) }
        assertFalse(DriveSnapshotCodec.validResume(base.library, base.listening.single().copy(entry = "unknown")))
        assertFalse(DriveSnapshotCodec.validResume(base.library, base.listening.single().copy(part = 1100)))
    }
    @Test fun restoreRescreensFlagsAndKeepsPendingDraftsOffShelf() {
        var library = sample().library
        val profile = library.profiles.single().id
        library = library.saveDraft(profile, "Old pending", text, true)
        val pending = library.stories.last().id
        val unsafe = library.stories.first().copy(text = text + " weapon")
        val forged = library.copy(stories = listOf(unsafe, library.stories.last())).checked()
        val next = DriveSnapshotCodec.forRestore(DriveSnapshot(forged, TokenSize.MEDIUM), FamilyLibrary())
        assertTrue(next.library.shelf(profile).isEmpty())
        assertFalse(next.library.stories.first { it.id == pending }.approved)
        assertFalse(next.library.stories.first().approved)
        assertTrue(next.library.stories.all { it.revision == 2 })
    }
    @Test fun restoreBumpsRevisionPastLocalAndKeepsGroupEntryIdentity() {
        val remote = sample()
        val old = remote.library.copy(stories = remote.library.stories.map { it.copy(revision = 10) })
        val next = DriveSnapshotCodec.forRestore(remote, old)
        assertEquals(11, next.library.stories.single().revision)
        assertEquals(remote.library.groups.single().entries, next.library.groups.single().entries)
        assertEquals(1, next.library.resolve(next.library.groups.single().id).size)
    }
    @Test fun anyLocalContentOrOrdinarySettingChangeChangesPreviewFingerprint() {
        val snapshot = sample(); val before = DriveSnapshotCodec.fingerprint(snapshot)
        assertNotEquals(before, DriveSnapshotCodec.fingerprint(snapshot.copy(tokens = TokenSize.LARGE)))
        assertNotEquals(before, DriveSnapshotCodec.fingerprint(snapshot.copy(library = snapshot.library.copy(fontSize = 30))))
        assertNotEquals(before, DriveSnapshotCodec.fingerprint(snapshot.copy(listening = emptyList())))
    }
    @Test fun tamperedCrossProfileQueueFailsClosed() {
        val root = JSONObject(String(DriveSnapshotCodec.encode(sample())))
        root.getJSONObject("library").getJSONArray("groups").getJSONObject(0).put("profile", java.util.UUID.randomUUID().toString())
        assertThrows(IllegalArgumentException::class.java) { DriveSnapshotCodec.decode(root.toString().toByteArray()) }
    }
}

package com.confluxdata.storyshelf

import org.junit.Assert.*
import org.junit.Test

class DriveAuthorizationTest {
    @Test fun developerFailureGivesRegistrationActionAndKeepsCode() {
        val message = DriveAuthorization.message(10)
        assertTrue(message.contains("error 10"))
        assertTrue(message.contains("signing SHA-1"))
        assertTrue(message.contains("Retrying alone will not fix registration"))
    }
    @Test fun networkAndCancellationAreNotLabelledAsDeveloperError() {
        assertTrue(DriveAuthorization.message(7).contains("network error"))
        assertTrue(DriveAuthorization.message(16).contains("cancelled"))
        assertTrue(DriveAuthorization.message(cancelled = true).contains("closed without granting"))
        assertFalse(DriveAuthorization.message(7).contains("not correctly registered"))
    }
    @Test fun unknownStatusIsPreservedWithoutClaimingCause() {
        val message = DriveAuthorization.message(28444)
        assertTrue(message.contains("28444"))
        assertTrue(message.contains("local library is unchanged"))
    }
}

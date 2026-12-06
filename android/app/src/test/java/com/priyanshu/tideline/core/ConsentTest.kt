package com.priyanshu.tideline.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsentTest {
    @Test fun nothingIsLookedUpBeforeTheDisclosureIsAccepted() {
        assertFalse("access granted from Android settings is not consent", Consent.lyricsLookups(lyricsSwitchOn = true, disclosureAccepted = false))
        assertFalse(Consent.coverDownload(disclosureAccepted = false))
    }

    @Test fun theSwitchRowSaysWhenItIsOnButWaitingForConsent() {
        assertTrue(Consent.lyricsWaitingForConsent(lyricsSwitchOn = true, disclosureAccepted = false))
        assertFalse(Consent.lyricsWaitingForConsent(lyricsSwitchOn = true, disclosureAccepted = true))
        assertFalse("off is just off", Consent.lyricsWaitingForConsent(lyricsSwitchOn = false, disclosureAccepted = false))
    }

    @Test fun afterAcceptingTheLyricsSwitchDecides() {
        assertTrue(Consent.lyricsLookups(lyricsSwitchOn = true, disclosureAccepted = true))
        assertFalse(Consent.lyricsLookups(lyricsSwitchOn = false, disclosureAccepted = true))
        assertTrue(Consent.coverDownload(disclosureAccepted = true))
    }

    @Test fun theDialogComesUpByItselfWhenAccessWasGrantedBehindItsBack() {
        assertTrue(Consent.disclosureDue(accessGranted = true, disclosureAccepted = false, declinedThisVisit = false))
        assertFalse("already accepted", Consent.disclosureDue(accessGranted = true, disclosureAccepted = true, declinedThisVisit = false))
        assertFalse("no access yet: the setup button shows it", Consent.disclosureDue(accessGranted = false, disclosureAccepted = false, declinedThisVisit = false))
        assertFalse("Not now is respected for this visit", Consent.disclosureDue(accessGranted = true, disclosureAccepted = false, declinedThisVisit = true))
    }

    @Test fun theDisclosureStandsOnlyInFrontOfGrantingAccess() {
        assertFalse("not granted, never accepted: the dialog first", Consent.accessRowOpensSettings(accessGranted = false, disclosureAccepted = false))
        assertTrue("accepted once: no second explanation", Consent.accessRowOpensSettings(accessGranted = false, disclosureAccepted = true))
        assertTrue("access is on: Android's page opens so it can be switched off, with no consent recorded",
            Consent.accessRowOpensSettings(accessGranted = true, disclosureAccepted = false))
        assertTrue(Consent.accessRowOpensSettings(accessGranted = true, disclosureAccepted = true))
    }

    @Test fun thePromptMatchesWhetherThereIsANextScreen() {
        assertEquals(ConsentPrompt.ACCESS, Consent.prompt(accessGranted = false, disclosureAccepted = false))
        assertEquals("access already on: nothing to switch on, only the lookups to allow",
            ConsentPrompt.LOOKUPS, Consent.prompt(accessGranted = true, disclosureAccepted = false))
        assertNull(Consent.prompt(accessGranted = true, disclosureAccepted = true))
        assertNull(Consent.prompt(accessGranted = false, disclosureAccepted = true))
    }

    @Test fun theWidgetBubbleLeavesTheSwitchAloneUntilTheDisclosureIsAccepted() {
        assertTrue(Consent.switchAfterBubbleTap(lyricsSwitchOn = true, disclosureAccepted = false))
        assertFalse(Consent.switchAfterBubbleTap(lyricsSwitchOn = false, disclosureAccepted = false))
        assertFalse(Consent.switchAfterBubbleTap(lyricsSwitchOn = true, disclosureAccepted = true))
        assertTrue(Consent.switchAfterBubbleTap(lyricsSwitchOn = false, disclosureAccepted = true))
    }
}

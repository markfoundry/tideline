package com.priyanshu.tideline.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsentTest {
    @Test fun nothingIsLookedUpBeforeTheDisclosureIsAccepted() {
        assertFalse("access granted from Android settings is not consent", Consent.lyricsLookups(lyricsSwitchOn = true, disclosureAccepted = false))
        assertFalse(Consent.coverDownload(disclosureAccepted = false))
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

    @Test fun theSettingsPageNeverOpensBeforeTheDialogWasAccepted() {
        assertTrue(Consent.disclosureBeforeSettings(disclosureAccepted = false))
        assertFalse(Consent.disclosureBeforeSettings(disclosureAccepted = true))
    }
}

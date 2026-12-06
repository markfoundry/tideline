package com.priyanshu.tideline.core

/**
 * Nothing about the song leaves the phone until the user has read the notification access disclosure and chosen
 * Continue. Notification access can also be switched on straight from Android's settings, without ever seeing the
 * dialog, so access alone is not consent: the app keeps its own "accepted" flag and asks here.
 */
object Consent {
    /** Lyrics are looked up (and shown) only with the Show lyrics switch on and the disclosure accepted. */
    fun lyricsLookups(lyricsSwitchOn: Boolean, disclosureAccepted: Boolean): Boolean = lyricsSwitchOn && disclosureAccepted

    /** A cover is downloaded from a player-supplied address only once the disclosure is accepted. */
    fun coverDownload(disclosureAccepted: Boolean): Boolean = disclosureAccepted

    /**
     * The dialog is shown on its own when access is already on but was never accepted in the app, unless the user
     * already said "Not now" in this visit.
     */
    fun disclosureDue(accessGranted: Boolean, disclosureAccepted: Boolean, declinedThisVisit: Boolean): Boolean =
        accessGranted && !disclosureAccepted && !declinedThisVisit

    /** The button that opens Android's notification access page goes through the dialog until it was accepted once. */
    fun disclosureBeforeSettings(disclosureAccepted: Boolean): Boolean = !disclosureAccepted
}

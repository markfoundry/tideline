package com.priyanshu.tideline.core

/**
 * Nothing about the song leaves the phone until the user has read the notification access disclosure and chosen
 * Continue. Notification access can also be switched on straight from Android's settings, without ever seeing the
 * dialog, so access alone is not consent: the app keeps its own "accepted" flag and asks here.
 */
object Consent {
    /** Lyrics are looked up (and shown) only with the Show lyrics switch on and the disclosure accepted. */
    fun lyricsLookups(lyricsSwitchOn: Boolean, disclosureAccepted: Boolean): Boolean = lyricsSwitchOn && disclosureAccepted

    /** The Show lyrics switch is on but nothing is looked up yet: its row has to say so, not "Synced lyrics from LRCLIB". */
    fun lyricsWaitingForConsent(lyricsSwitchOn: Boolean, disclosureAccepted: Boolean): Boolean = lyricsSwitchOn && !disclosureAccepted

    /** A cover is downloaded from a player-supplied address only once the disclosure is accepted. */
    fun coverDownload(disclosureAccepted: Boolean): Boolean = disclosureAccepted

    /**
     * What still has to be asked. Before access is granted it is the disclosure that leads to Android's page
     * ([ConsentPrompt.ACCESS]). With access already on (switched on in Android's settings, behind the dialog's back)
     * there is no next screen, so it is a prompt that only allows the lookups ([ConsentPrompt.LOOKUPS]).
     */
    fun prompt(accessGranted: Boolean, disclosureAccepted: Boolean): ConsentPrompt? = when {
        disclosureAccepted -> null
        accessGranted -> ConsentPrompt.LOOKUPS
        else -> ConsentPrompt.ACCESS
    }

    /** The lookups prompt comes up on its own once per visit: "Not now" is respected until the app is opened again. */
    fun disclosureDue(accessGranted: Boolean, disclosureAccepted: Boolean, declinedThisVisit: Boolean): Boolean =
        prompt(accessGranted, disclosureAccepted) == ConsentPrompt.LOOKUPS && !declinedThisVisit

    /**
     * The Notification access row. The disclosure stands only in front of granting. With access on, the row opens
     * Android's page straight away, so saying "Not now" never leaves the user without a way to switch access off.
     */
    fun accessRowOpensSettings(accessGranted: Boolean, disclosureAccepted: Boolean): Boolean = accessGranted || disclosureAccepted

    /**
     * The widget's lyrics bubble flips the Show lyrics switch only once the disclosure was accepted. Before that the
     * bubble shows "off" whatever the switch says, so a tap that flipped the switch would change a setting the user
     * cannot see. It opens the prompt instead.
     */
    fun switchAfterBubbleTap(lyricsSwitchOn: Boolean, disclosureAccepted: Boolean): Boolean =
        if (disclosureAccepted) !lyricsSwitchOn else lyricsSwitchOn
}

enum class ConsentPrompt { ACCESS, LOOKUPS }

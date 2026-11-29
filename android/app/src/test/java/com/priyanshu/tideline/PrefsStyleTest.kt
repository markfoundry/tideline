package com.priyanshu.tideline

import org.junit.Assert.assertEquals
import org.junit.Test

class PrefsStyleTest {
    @Test fun cardIsTheDefault() {
        assertEquals(WidgetStyle.CARD, Prefs.styleFrom(null))
        assertEquals(WidgetStyle.CARD, Prefs.styleFrom("GONE"))
    }

    @Test fun aStoredChoiceIsKept() {
        assertEquals(WidgetStyle.ART, Prefs.styleFrom("ART"))
        assertEquals(WidgetStyle.CLEAN, Prefs.styleFrom("CLEAN"))
    }
}

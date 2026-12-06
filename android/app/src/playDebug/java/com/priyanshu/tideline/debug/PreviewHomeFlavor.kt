package com.priyanshu.tideline.debug

import androidx.compose.runtime.Composable
import com.priyanshu.tideline.ui.AboutGroup
import com.priyanshu.tideline.ui.HomeFlavor

/** The play build's About group. It has no scenarios of its own. */
@Suppress("UNUSED_PARAMETER")
internal fun previewHomeFlavor(scenario: String): HomeFlavor = object : HomeFlavor {
    @Composable
    override fun LastGroup(dark: Boolean) = AboutGroup("0.1.0", onPrivacyPolicy = {}, dark = dark)
}

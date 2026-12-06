package com.priyanshu.tideline.data

import com.priyanshu.tideline.BuildConfig

/** Sent with every request Tideline makes: the app, its version and where to reach its maker, as LRCLIB asks. */
object UserAgent {
    val value = "Tideline/${BuildConfig.VERSION_NAME} (https://github.com/markfoundry/tideline)"
}

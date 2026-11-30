package com.priyanshu.tideline

import android.app.Application
import com.priyanshu.tideline.media.SelfHeal

class TidelineApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SelfHeal.run(this)
    }
}

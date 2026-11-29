package org.santayn.skillcheck.mobile

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.santayn.skillcheck.mobile.di.initKoin

class SkillCheckApp : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin { androidContext(this@SkillCheckApp) }
    }
}

package org.santayn.skillcheck.mobile.di

import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module
import org.santayn.skillcheck.mobile.core.network.AndroidConnectivityObserver
import org.santayn.skillcheck.mobile.core.network.ConnectivityObserver
import org.santayn.skillcheck.mobile.core.platform.AndroidTextSpeaker
import org.santayn.skillcheck.mobile.core.platform.TextSpeaker
import org.santayn.skillcheck.mobile.core.storage.EncryptedPrefsStore
import org.santayn.skillcheck.mobile.core.storage.PlatformStores
import org.santayn.skillcheck.mobile.core.storage.SharedPrefsStore

actual fun platformModule(): Module = module {
    single {
        PlatformStores(
            settings = SharedPrefsStore(androidContext(), "skill_check_settings"),
            secure = EncryptedPrefsStore(androidContext(), "skill_check_secure"),
            dataDir = androidContext().filesDir.absolutePath,
        )
    }
    single<ConnectivityObserver> { AndroidConnectivityObserver(androidContext()) }
    single<TextSpeaker> { AndroidTextSpeaker(androidContext()) }
}

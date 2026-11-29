package org.santayn.skillcheck.mobile.di

import org.koin.core.module.Module
import org.koin.dsl.module
import org.santayn.skillcheck.mobile.core.network.ConnectivityObserver
import org.santayn.skillcheck.mobile.core.network.IosConnectivityObserver
import org.santayn.skillcheck.mobile.core.platform.IosTextSpeaker
import org.santayn.skillcheck.mobile.core.platform.TextSpeaker
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import org.santayn.skillcheck.mobile.core.storage.PlatformStores
import org.santayn.skillcheck.mobile.core.storage.keychainStore
import org.santayn.skillcheck.mobile.core.storage.userDefaultsStore

actual fun platformModule(): Module = module {
    single { PlatformStores(settings = userDefaultsStore(), secure = keychainStore(), dataDir = appDataDir()) }
    single<ConnectivityObserver> { IosConnectivityObserver() }
    single<TextSpeaker> { IosTextSpeaker() }
}

/** Application Support/<bundle> — данные, которые не должны попадать в общий доступ. */
private fun appDataDir(): String {
    val base = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
        .first() as String
    return "$base/SkillCheck"
}

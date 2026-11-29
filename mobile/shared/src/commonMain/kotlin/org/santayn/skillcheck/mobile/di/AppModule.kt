package org.santayn.skillcheck.mobile.di

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import kotlinx.io.files.Path
import org.santayn.skillcheck.mobile.core.files.OfflineFiles
import org.santayn.skillcheck.mobile.core.network.ApiClient
import org.santayn.skillcheck.mobile.core.network.AppJson
import org.santayn.skillcheck.mobile.core.network.NetworkStatus
import org.santayn.skillcheck.mobile.core.network.createHttpClient
import org.santayn.skillcheck.mobile.core.storage.FileBlobStore
import org.santayn.skillcheck.mobile.core.storage.OfflineFilesLimit
import org.santayn.skillcheck.mobile.core.storage.ResponseCache
import org.santayn.skillcheck.mobile.core.session.SessionManager
import org.santayn.skillcheck.mobile.core.storage.AppSettings
import org.santayn.skillcheck.mobile.core.storage.PlatformStores
import org.santayn.skillcheck.mobile.data.api.*
import org.santayn.skillcheck.mobile.domain.ContextCache
import org.santayn.skillcheck.mobile.domain.EmployeeContextLoader
import org.santayn.skillcheck.mobile.domain.MentorContextLoader
import org.santayn.skillcheck.mobile.domain.AttemptDraftStore
import org.santayn.skillcheck.mobile.domain.AiFeatures
import org.santayn.skillcheck.mobile.domain.MentorSkillSelection

/** Платформенные зависимости: хранилища, наблюдатель сети, синтез речи (Context на Android). */
expect fun platformModule(): Module

val coreModule = module {
    single { AppJson }
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single { createHttpClient(get()) }
    single { AppSettings(get<PlatformStores>().settings) }
    single { SessionManager(get(), get(), get<PlatformStores>().secure, get(), get()) }
    single { NetworkStatus(get(), get(), NetworkStatus.httpProbe(get(), get())) }
    single { ResponseCache(FileBlobStore(Path(get<PlatformStores>().dataDir, "http-cache")), get()) }
    single {
        val settings = get<AppSettings>()
        OfflineFiles(Path(get<PlatformStores>().dataDir, "offline-files").toString()) { OfflineFilesLimit.bytes(settings.offlineFilesLimitMb.value) }
    }
    single { ApiClient(get(), get(), get(), get(), get(), get()) }
    single { ContextCache() }
    single { AttemptDraftStore(get<PlatformStores>().settings, get()) }
    single { MentorSkillSelection(get<PlatformStores>().settings) }
}

val apiModule = module {
    singleOf(::DepartmentsApi)
    singleOf(::TeamsApi)
    singleOf(::SkillsApi)
    singleOf(::UsersApi)
    singleOf(::RolesApi)
    singleOf(::MembershipsApi)
    singleOf(::MentoringApi)
    singleOf(::CoursesApi)
    singleOf(::ArticlesApi)
    singleOf(::TopicsApi)
    singleOf(::QuestionsApi)
    singleOf(::AssessmentsApi)
    singleOf(::LearningApi)
    singleOf(::ResultsApi)
    singleOf(::DatabaseBackupsApi)
    singleOf(::AiApi)
    singleOf(::AiFeatures)
    singleOf(::EmployeeContextLoader)
    singleOf(::MentorContextLoader)
}

fun appModules(): List<Module> = listOf(platformModule(), coreModule, apiModule, viewModelModule)

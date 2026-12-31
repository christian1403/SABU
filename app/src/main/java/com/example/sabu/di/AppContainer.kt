package com.example.sabu.di

import android.content.Context
import android.os.Build
import com.example.sabu.BuildConfig
import com.example.sabu.data.SessionManager
import com.example.sabu.data.local.EncryptedSessionStore
import com.example.sabu.data.local.LocalCategoryStore
import com.example.sabu.data.local.ReaderPrefs
import com.example.sabu.data.repository.BookFileRepository
import com.example.sabu.data.repository.FakeBookFileRepository
import com.example.sabu.data.repository.RemoteBookFileRepository
import com.example.sabu.data.local.SharedPrefsKeyValueStore
import com.example.sabu.data.remote.ApiClient
import com.example.sabu.data.repository.AuthRepository
import com.example.sabu.data.repository.ExploreRepository
import com.example.sabu.data.repository.FakeAuthRepository
import com.example.sabu.data.repository.FakeExploreRepository
import com.example.sabu.data.repository.FakeImportRepository
import com.example.sabu.data.repository.FakeLibraryRepository
import com.example.sabu.data.repository.ImportRepository
import com.example.sabu.data.repository.LegacyCategoryMigrator
import com.example.sabu.data.repository.LibraryRepository
import com.example.sabu.data.repository.RemoteAuthRepository
import com.example.sabu.data.repository.RemoteExploreRepository
import com.example.sabu.data.repository.RemoteImportRepository
import com.example.sabu.data.repository.RemoteLibraryRepository
import com.example.sabu.notification.AndroidImportNotifier
import com.example.sabu.notification.PushTokenSync
import com.example.sabu.notification.PushTokens
import com.example.sabu.ui.importbook.ImportNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(
    context: Context,
    useDummyAuth: Boolean = BuildConfig.USE_DUMMY_AUTH,
    useDummyLibrary: Boolean = BuildConfig.USE_DUMMY_LIBRARY,
    useDummyExplore: Boolean = BuildConfig.USE_DUMMY_EXPLORE,
) {

    private val appContext = context.applicationContext

    val session = SessionManager(EncryptedSessionStore(appContext))

    private val api by lazy { ApiClient.create(session) }

    val mediaHttpClient by lazy { ApiClient.mediaClient(session) }

    private val fakeLibrary by lazy { FakeLibraryRepository() }

    private val legacyCategories by lazy {
        val userId = { session.user?.id }
        LegacyCategoryMigrator(api, LocalCategoryStore(SharedPrefsKeyValueStore(appContext), userId), userId)
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

    val authRepository: AuthRepository =
        if (useDummyAuth) {
            FakeAuthRepository(session)
        } else {
            RemoteAuthRepository(api, session, deviceName, fcmToken = { PushTokens.current(appContext) })
        }

    val pushTokenSync: PushTokenSync? =
        if (useDummyAuth) null else PushTokenSync(api, session, deviceName, appScope)

    val importNotifier: ImportNotifier = AndroidImportNotifier(appContext)

    val libraryRepository: LibraryRepository =
        if (useDummyLibrary) fakeLibrary else RemoteLibraryRepository(api, legacyCategories)

    val importRepository: ImportRepository =
        if (useDummyLibrary) {
            FakeImportRepository(fakeLibrary)
        } else {
            RemoteImportRepository(api, appContext.contentResolver)
        }

    val bookFileRepository: BookFileRepository =
        if (useDummyLibrary) {
            FakeBookFileRepository()
        } else {
            RemoteBookFileRepository(mediaHttpClient, BuildConfig.API_BASE_URL, appContext.cacheDir)
        }

    val readerPrefs: ReaderPrefs by lazy {
        ReaderPrefs(SharedPrefsKeyValueStore(appContext, "sabu_reader"), userId = { session.user?.id })
    }

    val exploreRepository: ExploreRepository =
        if (useDummyExplore) FakeExploreRepository(fakeLibrary) else RemoteExploreRepository(api)
}

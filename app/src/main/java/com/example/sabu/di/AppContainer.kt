package com.example.sabu.di

import android.content.Context
import android.os.Build
import com.example.sabu.BuildConfig
import com.example.sabu.data.SessionManager
import com.example.sabu.data.local.LocalCategoryStore
import com.example.sabu.data.local.SharedPrefsKeyValueStore
import com.example.sabu.data.remote.ApiClient
import com.example.sabu.data.repository.AuthRepository
import com.example.sabu.data.repository.ExploreRepository
import com.example.sabu.data.repository.FakeAuthRepository
import com.example.sabu.data.repository.FakeExploreRepository
import com.example.sabu.data.repository.FakeImportRepository
import com.example.sabu.data.repository.FakeLibraryRepository
import com.example.sabu.data.repository.ImportRepository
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

/**
 * Dependency injection sederhana (manual). Satu-satunya tempat yang memilih antara data dummy
 * dan API sungguhan, berdasarkan flag di app/build.gradle.kts:
 * - `USE_DUMMY_AUTH`    → Masuk, Daftar, Keluar
 * - `USE_DUMMY_LIBRARY` → Pustaka & Impor
 * - `USE_DUMMY_EXPLORE` → Jelajah
 */
class AppContainer(
    context: Context,
    useDummyAuth: Boolean = BuildConfig.USE_DUMMY_AUTH,
    useDummyLibrary: Boolean = BuildConfig.USE_DUMMY_LIBRARY,
    useDummyExplore: Boolean = BuildConfig.USE_DUMMY_EXPLORE,
) {

    private val appContext = context.applicationContext

    val session = SessionManager()

    private val api by lazy { ApiClient.create(session) }

    // Dummy impor & Jelajah menulis ke dummy pustaka yang sama, supaya buku baru langsung terlihat.
    private val fakeLibrary by lazy { FakeLibraryRepository() }

    /** Kategori disimpan di HP per akun (API v1 belum punya endpoint kategori). */
    private val categoryStore by lazy {
        LocalCategoryStore(SharedPrefsKeyValueStore(appContext), userId = { session.user?.id })
    }

    /** Untuk pekerjaan di luar layar (mis. mengirim token FCM baru ke server). */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

    val authRepository: AuthRepository =
        if (useDummyAuth) {
            FakeAuthRepository(session)
        } else {
            // Token FCM ikut dikirim saat Masuk/Daftar/Keluar (null bila Firebase belum dipasang).
            RemoteAuthRepository(api, session, deviceName, fcmToken = { PushTokens.current(appContext) })
        }

    /** Kirim token FCM yang berganti ke server. Null di mode dummy (tidak ada server). */
    val pushTokenSync: PushTokenSync? =
        if (useDummyAuth) null else PushTokenSync(api, session, deviceName, appScope)

    /** Notifikasi lokal "impor selesai". */
    val importNotifier: ImportNotifier = AndroidImportNotifier(appContext)

    val libraryRepository: LibraryRepository =
        if (useDummyLibrary) fakeLibrary else RemoteLibraryRepository(api, categoryStore)

    val importRepository: ImportRepository =
        if (useDummyLibrary) {
            FakeImportRepository(fakeLibrary)
        } else {
            RemoteImportRepository(api, appContext.contentResolver, categoryStore)
        }

    val exploreRepository: ExploreRepository =
        if (useDummyExplore) FakeExploreRepository(fakeLibrary) else RemoteExploreRepository(api)
}

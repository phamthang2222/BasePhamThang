package com.phamthang.launcher.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.phamthang.launcher.common.ApplicationScope
import com.phamthang.launcher.common.IdGenerator
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.data.local.prefs.AppLibraryConfigDto
import com.phamthang.launcher.data.local.prefs.toDto
import com.phamthang.launcher.common.LauncherGson
import com.phamthang.launcher.common.suspendRunCatching
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import com.phamthang.launcher.domain.logic.AppLibraryReducer
import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.repository.AppLibraryRepository

internal class AppLibraryRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
    @LauncherGson private val gson: Gson,
    private val idGenerator: IdGenerator,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : AppLibraryRepository {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val stateMutex = Mutex()

    @Volatile
    private var isLoaded = false

    private val _config = MutableStateFlow(AppLibraryConfig())
    override val config: StateFlow<AppLibraryConfig> = _config.asStateFlow()

    init {
        applicationScope.launch(ioDispatcher) { ensureLoaded() }
    }

    override suspend fun createFolder(
        name: String,
        reservedNames: Set<String>,
    ): Result<CustomLibraryFolder> = withContext(NonCancellable + ioDispatcher) {
        suspendRunCatching {
            stateMutex.withLock {
                ensureLoadedLocked()
                val (next, folder) = AppLibraryReducer.createFolder(
                    config = _config.value,
                    id = idGenerator.newId(),
                    name = name,
                    reservedNames = reservedNames,
                ).getOrThrow()
                persistLocked(next)
                folder
            }
        }
    }

    override suspend fun renameFolder(
        folderId: String,
        newName: String,
        reservedNames: Set<String>,
    ): Result<Unit> = withContext(NonCancellable + ioDispatcher) {
        suspendRunCatching {
            stateMutex.withLock {
                ensureLoadedLocked()
                val next = AppLibraryReducer.renameFolder(
                    config = _config.value,
                    folderId = folderId,
                    newName = newName,
                    reservedNames = reservedNames,
                ).getOrThrow()
                if (next != _config.value) {
                    persistLocked(next)
                }
            }
        }
    }

    override suspend fun deleteFolder(folderId: String): Result<Unit> =
        withContext(NonCancellable + ioDispatcher) {
            suspendRunCatching {
                stateMutex.withLock {
                    ensureLoadedLocked()
                    val next = AppLibraryReducer.deleteFolder(_config.value, folderId)
                    if (next != _config.value) {
                        persistLocked(next)
                    }
                }
            }
        }

    override suspend fun setAppFolder(appKey: String, folderRef: String?): Result<Unit> =
        withContext(NonCancellable + ioDispatcher) {
            suspendRunCatching {
                stateMutex.withLock {
                    ensureLoadedLocked()
                    val next = AppLibraryReducer.setAppFolder(_config.value, appKey, folderRef)
                        .getOrThrow()
                    if (next != _config.value) {
                        persistLocked(next)
                    }
                }
            }
        }

    override suspend fun setFolderApps(
        folderRef: String,
        appKeys: Set<String>,
        allAppKeys: Set<String>,
    ): Result<Unit> = withContext(NonCancellable + ioDispatcher) {
        suspendRunCatching {
            stateMutex.withLock {
                ensureLoadedLocked()
                val next = AppLibraryReducer.setFolderApps(
                    config = _config.value,
                    folderRef = folderRef,
                    appKeys = appKeys,
                    allAppKeys = allAppKeys,
                ).getOrThrow()
                if (next != _config.value) {
                    persistLocked(next)
                }
            }
        }
    }

    override suspend fun resetAll(): Result<Unit> =
        withContext(NonCancellable + ioDispatcher) {
            suspendRunCatching {
                stateMutex.withLock {
                    ensureLoadedLocked()
                    if (!_config.value.hasChanges && prefs.all.isEmpty()) return@withLock
                    check(prefs.edit().clear().commit()) {
                        "Failed to clear app library config"
                    }
                    _config.value = AppLibraryConfig()
                }
            }
        }

    override fun hasChanges(): Boolean = _config.value.hasChanges

    private suspend fun ensureLoaded() {
        if (isLoaded) return
        withContext(ioDispatcher) {
            stateMutex.withLock { ensureLoadedLocked() }
        }
    }

    private fun ensureLoadedLocked() {
        if (isLoaded) return
        _config.value = readConfig()
        isLoaded = true
    }

    private fun persistLocked(next: AppLibraryConfig) {
        val json = gson.toJson(next.toDto())
        check(prefs.edit().putString(KEY_CONFIG, json).commit()) {
            "Failed to save app library config"
        }
        _config.value = next
    }

    private fun readConfig(): AppLibraryConfig = runCatching {
        val json = prefs.getString(KEY_CONFIG, null) ?: return AppLibraryConfig()
        gson.fromJson(json, AppLibraryConfigDto::class.java)?.toDomain() ?: AppLibraryConfig()
    }.getOrDefault(AppLibraryConfig())

    companion object {
        const val PREFS_NAME = "launcher_app_library"
        private const val KEY_CONFIG = "config_json"
    }
}

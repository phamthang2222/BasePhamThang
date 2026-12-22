package com.phamthang.launcher.library

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppLibraryRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
) : AppLibraryRepository {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val gson = Gson()
    private val writeMutex = Mutex()

    private val _config = MutableStateFlow(readConfig())
    override val config: StateFlow<AppLibraryConfig> = _config.asStateFlow()

    override suspend fun createFolder(
        name: String,
        reservedNames: Set<String>,
    ): Result<CustomLibraryFolder> = withContext(NonCancellable + Dispatchers.IO) {
        runCatching {
            writeMutex.withLock {
                val (next, folder) = AppLibraryReducer.createFolder(
                    config = _config.value,
                    id = UUID.randomUUID().toString(),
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
    ): Result<Unit> = withContext(NonCancellable + Dispatchers.IO) {
        runCatching {
            writeMutex.withLock {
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
        withContext(NonCancellable + Dispatchers.IO) {
            runCatching {
                writeMutex.withLock {
                    val next = AppLibraryReducer.deleteFolder(_config.value, folderId)
                    if (next != _config.value) {
                        persistLocked(next)
                    }
                }
            }
        }

    override suspend fun setAppFolder(appKey: String, folderRef: String?): Result<Unit> =
        withContext(NonCancellable + Dispatchers.IO) {
            runCatching {
                writeMutex.withLock {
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
    ): Result<Unit> = withContext(NonCancellable + Dispatchers.IO) {
        runCatching {
            writeMutex.withLock {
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
        withContext(NonCancellable + Dispatchers.IO) {
            runCatching {
                writeMutex.withLock {
                    if (!_config.value.hasChanges && prefs.all.isEmpty()) return@withLock
                    check(prefs.edit().clear().commit()) {
                        "Failed to clear app library config"
                    }
                    _config.value = AppLibraryConfig()
                }
            }
        }

    override fun hasChanges(): Boolean = _config.value.hasChanges

    private fun persistLocked(next: AppLibraryConfig) {
        val json = gson.toJson(next)
        check(prefs.edit().putString(KEY_CONFIG, json).commit()) {
            "Failed to save app library config"
        }
        _config.value = next
    }

    private fun readConfig(): AppLibraryConfig = runCatching {
        val json = prefs.getString(KEY_CONFIG, null) ?: return AppLibraryConfig()
        val raw = gson.fromJson(json, RawAppLibraryConfig::class.java) ?: return AppLibraryConfig()
        val folders = raw.customFolders.orEmpty().mapNotNull { folder ->
            val id = folder?.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = folder.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            CustomLibraryFolder(id = id, name = name)
        }
        val overrides = raw.appFolderOverrides.orEmpty().mapNotNull { (key, value) ->
            if (key.isNullOrBlank() || value.isNullOrBlank()) return@mapNotNull null
            if (!FolderNameValidation.isValidFolderRef(value, folders)) return@mapNotNull null
            key to value
        }.toMap()
        AppLibraryConfig(customFolders = folders, appFolderOverrides = overrides)
    }.getOrDefault(AppLibraryConfig())

    private data class RawFolder(
        val id: String? = null,
        val name: String? = null,
    )

    private data class RawAppLibraryConfig(
        val customFolders: List<RawFolder?>? = null,
        val appFolderOverrides: Map<String?, String?>? = null,
    )

    companion object {
        const val PREFS_NAME = "launcher_app_library"
        private const val KEY_CONFIG = "config_json"
    }
}

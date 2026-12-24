package com.phamthang.launcher.data.local.prefs

import com.google.gson.annotations.SerializedName
import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.library.FolderNameValidation

/** SharedPreferences DTO for [CustomLibraryFolder]; field names preserve legacy JSON compatibility. */
internal data class CustomLibraryFolderDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
)

/** SharedPreferences DTO for [AppLibraryConfig]; field names preserve legacy JSON compatibility. */
internal data class AppLibraryConfigDto(
    @SerializedName("customFolders") val customFolders: List<CustomLibraryFolderDto?>? = null,
    @SerializedName("appFolderOverrides") val appFolderOverrides: Map<String?, String?>? = null,
) {
    fun toDomain(): AppLibraryConfig {
        val folders = customFolders.orEmpty().mapNotNull { folder ->
            val id = folder?.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = folder.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            CustomLibraryFolder(id = id, name = name)
        }
        val overrides = appFolderOverrides.orEmpty().mapNotNull { (key, value) ->
            if (key.isNullOrBlank() || value.isNullOrBlank()) return@mapNotNull null
            if (!FolderNameValidation.isValidFolderRef(value, folders)) return@mapNotNull null
            key to value
        }.toMap()
        return AppLibraryConfig(customFolders = folders, appFolderOverrides = overrides)
    }
}

internal fun AppLibraryConfig.toDto(): AppLibraryConfigDto = AppLibraryConfigDto(
    customFolders = customFolders.map { folder ->
        CustomLibraryFolderDto(id = folder.id, name = folder.name)
    },
    appFolderOverrides = LinkedHashMap<String?, String?>(appFolderOverrides),
)

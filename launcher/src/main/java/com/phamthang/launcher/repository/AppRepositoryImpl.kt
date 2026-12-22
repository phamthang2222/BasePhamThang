package com.phamthang.launcher.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.MediaStore
import com.phamthang.launcher.model.LauncherApp
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Đọc app bằng LauncherApps và tự đọc lại mỗi khi có app được cài, gỡ, cập nhật hoặc đổi tên tuỳ chỉnh. */
class AppRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val customAppNameRepository: CustomAppNameRepository,
) : AppRepository {

    private val launcherApps: LauncherApps? = context.getSystemService(LauncherApps::class.java)

    override fun observeApps(): Flow<List<LauncherApp>> =
        combine(observeInstalledApps(), customAppNameRepository.customNames) { apps, customNames ->
            apps.map { app ->
                val resolvedLabel = CustomAppNameRepository.resolveLabel(
                    appKey = app.key,
                    originalLabel = app.originalLabel,
                    overrides = customNames,
                )
                if (resolvedLabel == app.label) app else app.copy(label = resolvedLabel)
            }.sortedBy { it.label.lowercase() }
        }.distinctUntilChanged()

    private fun observeInstalledApps(): Flow<List<LauncherApp>> = callbackFlow {
        fun refresh() {
            launch(Dispatchers.IO) {
                send(runCatching { loadApps() }.getOrDefault(emptyList()))
            }
        }

        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) = refresh()
            override fun onPackageAdded(packageName: String?, user: UserHandle?) = refresh()
            override fun onPackageChanged(packageName: String?, user: UserHandle?) = refresh()
            override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = refresh()
            override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = refresh()
        }
        launcherApps?.registerCallback(callback, Handler(Looper.getMainLooper()))
        refresh()
        awaitClose { launcherApps?.unregisterCallback(callback) }
    }.conflate()

    /** Mọi app mở được của người dùng hiện tại, trừ chính launcher này. */
    private fun loadApps(): List<LauncherApp> {
        val user = Process.myUserHandle()
        val activities = launcherApps?.getActivityList(null, user).orEmpty()
        return activities
            .filter { it.componentName.packageName != context.packageName }
            .map { info ->
                val rawLabel = info.label?.toString().orEmpty()
                LauncherApp(
                    key = info.componentName.flattenToShortString(),
                    packageName = info.componentName.packageName,
                    activityName = info.componentName.className,
                    label = rawLabel,
                    category = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        info.applicationInfo.category
                    } else {
                        ApplicationInfo.CATEGORY_UNDEFINED
                    },
                    user = user,
                    firstInstallTime = info.firstInstallTime,
                    originalLabel = rawLabel,
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    override suspend fun preferredDockPackages(): List<String> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com")),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        ).mapNotNull { intent ->
            runCatching {
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            }.getOrNull()
        }.filter { it != "android" }.distinct()
    }
}

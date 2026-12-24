package com.phamthang.launcher.data.repository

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
import android.os.UserManager
import android.provider.MediaStore
import com.phamthang.launcher.coredata.R
import com.phamthang.launcher.common.ApplicationScope
import com.phamthang.launcher.common.DefaultDispatcher
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.domain.repository.AppLanguage
import com.phamthang.launcher.platform.locale.withLanguage
import com.phamthang.launcher.domain.model.app.LauncherApp
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.CustomAppNameRepository

/**
 * Đọc app bằng LauncherApps và tự đọc lại mỗi khi có app được cài, gỡ, cập nhật hoặc đổi tên tuỳ chỉnh.
 * Mọi màn hình dùng chung một danh sách, nên bản đọc sẵn ở màn "Hello" được Launcher dùng lại ngay.
 */
internal class AppRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val customAppNameRepository: CustomAppNameRepository,
    private val appLanguage: AppLanguage,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : AppRepository {

    private val launcherApps: LauncherApps? = context.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager? = context.getSystemService(UserManager::class.java)

    /** Không còn màn nào dùng thì vẫn theo dõi thêm [KEEP_ALIVE_MS] rồi mới bỏ, nên danh sách giữ lại không bị cũ. */
    private val installedApps: Flow<List<LauncherApp>> = observeInstalledApps().shareIn(
        scope = applicationScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = KEEP_ALIVE_MS, replayExpirationMillis = 0),
        replay = 1,
    )

    override fun observeApps(): Flow<List<LauncherApp>> =
        combine(installedApps, customAppNameRepository.customNames, appLanguage.code) { apps, customNames, language ->
            val settingsLabel = settingsLabel(language)
            apps.map { installed ->
                // Danh sách dùng chung có thể được đọc trước khi đổi ngôn ngữ, nên đặt lại tên mục Setting ở đây.
                val app = if (installed.isLauncherSettings) {
                    installed.copy(label = settingsLabel, originalLabel = settingsLabel)
                } else {
                    installed
                }
                val resolvedLabel = CustomAppNameRepository.resolveLabel(
                    appKey = app.key,
                    originalLabel = app.originalLabel,
                    overrides = customNames,
                )
                if (resolvedLabel == app.label) app else app.copy(label = resolvedLabel)
            }.sortedWith(APP_ORDER)
        }.flowOn(defaultDispatcher).distinctUntilChanged()

    private fun observeInstalledApps(): Flow<List<LauncherApp>> = callbackFlow {
        fun refresh() {
            launch(ioDispatcher) {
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

    /** Mục Setting của launcher và mọi app mở được của người dùng hiện tại (trừ chính launcher này). */
    private fun loadApps(): List<LauncherApp> {
        val user = Process.myUserHandle()
        val userSerial = userManager?.getSerialNumberForUser(user) ?: 0L
        val activities = launcherApps?.getActivityList(null, user).orEmpty()
        val installed = activities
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
                    userSerial = userSerial,
                    firstInstallTime = info.firstInstallTime,
                    originalLabel = rawLabel,
                )
            }
        return (installed + settingsEntry(userSerial)).sortedWith(APP_ORDER)
    }

    /** Mục "Setting + tên app": dùng tên và icon của chính app, nên đổi app_name hay logo thì tự đổi theo. */
    private fun settingsEntry(userSerial: Long): LauncherApp {
        return LauncherApp(
            key = LauncherApp.settingsKey(context.packageName),
            packageName = context.packageName,
            activityName = LauncherApp.SETTINGS_ACTIVITY_NAME,
            label = settingsLabel(appLanguage.code.value),
            category = ApplicationInfo.CATEGORY_UNDEFINED,
            userSerial = userSerial,
        )
    }

    /** Tên mục Setting theo ngôn ngữ [languageCode] chọn trong app. */
    private fun settingsLabel(languageCode: String): String {
        val appName = context.applicationInfo.loadLabel(context.packageManager)
        return context.withLanguage(languageCode).getString(R.string.launcher_settings_app_label, appName)
    }

    override suspend fun preferredDockPackages(): List<String> = withContext(ioDispatcher) {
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

    private companion object {
        /** Đủ để người dùng đọc màn "Hello" rồi mới bấm vào Launcher. */
        const val KEEP_ALIVE_MS = 60_000L

        /** Mục Setting của launcher đứng đầu, các app còn lại theo tên. */
        val APP_ORDER: Comparator<LauncherApp> =
            compareByDescending<LauncherApp> { it.isLauncherSettings }.thenBy { it.label.lowercase() }
    }
}

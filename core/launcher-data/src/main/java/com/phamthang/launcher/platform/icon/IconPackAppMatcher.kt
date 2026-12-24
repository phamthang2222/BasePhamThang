package com.phamthang.launcher.platform.icon

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.phamthang.launcher.domain.model.app.LauncherApp
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import com.phamthang.launcher.domain.model.theme.IconSlot

/**
 * Matches installed [LauncherApp] instances to canonical [IconSlot] entries using:
 * 1. Curated well-known Android package names map.
 * 2. Cached default system intent resolution fallback via `PackageManager`.
 *
 * Returns `null` for unmatched apps so the launcher keeps their original icon.
 */
@Singleton
class IconPackAppMatcher @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val intentCache = ConcurrentHashMap<String, IconSlot>()

    @Volatile
    private var intentCacheInitialized = false

    fun match(app: LauncherApp): IconSlot? = match(
        packageName = app.packageName,
        intentMatches = getIntentFallbackMap(),
    )

    private fun getIntentFallbackMap(): Map<String, IconSlot> {
        if (intentCacheInitialized) return intentCache
        synchronized(this) {
            if (intentCacheInitialized) return intentCache
            resolveDefaultPackages().forEach { (pkg, slot) ->
                intentCache.putIfAbsent(pkg, slot)
            }
            intentCacheInitialized = true
        }
        return intentCache
    }

    private fun resolveDefaultPackages(): Map<String, IconSlot> {
        val result = LinkedHashMap<String, IconSlot>()
        fun record(intent: Intent, slot: IconSlot) {
            val pkg = runCatching {
                context.packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName
            }.getOrNull()
            if (!pkg.isNullOrBlank() && pkg != SYSTEM_RESOLVER_PACKAGE) {
                result.putIfAbsent(pkg, slot)
            }
        }

        record(Intent(Intent.ACTION_DIAL), IconSlot.PHONE)
        record(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING), IconSlot.MESSAGES)
        record(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER), IconSlot.CHROME)
        record(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL), IconSlot.MAIL)
        record(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR), IconSlot.CALENDAR)
        record(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS), IconSlot.CONTACTS)
        record(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS), IconSlot.MAPS)
        record(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC), IconSlot.MUSIC)
        record(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY), IconSlot.PHOTOS)
        record(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_FILES), IconSlot.FILES)
        record(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR), IconSlot.CALCULATOR)
        record(Intent(MediaStore.ACTION_IMAGE_CAPTURE), IconSlot.CAMERA)
        record(Intent(AlarmClock.ACTION_SHOW_ALARMS), IconSlot.CLOCK)
        record(Intent(Settings.ACTION_SETTINGS), IconSlot.SETTINGS)
        return result
    }

    companion object {
        private const val SYSTEM_RESOLVER_PACKAGE = "android"

        /** Pure matching function usable in JVM unit tests without Android framework mocks. */
        fun match(
            packageName: String,
            intentMatches: Map<String, IconSlot> = emptyMap(),
        ): IconSlot? = KNOWN_PACKAGES[packageName] ?: intentMatches[packageName]

        /** Pure package-name lookup against the curated well-known package table. */
        fun matchByPackageName(packageName: String): IconSlot? = KNOWN_PACKAGES[packageName]

        private val KNOWN_PACKAGES: Map<String, IconSlot> = mapOf(
            // Phone
            "com.google.android.dialer" to IconSlot.PHONE,
            "com.android.dialer" to IconSlot.PHONE,
            "com.samsung.android.dialer" to IconSlot.PHONE,
            "com.samsung.android.incallui" to IconSlot.PHONE,
            "com.coloros.dialer" to IconSlot.PHONE,
            "com.oplus.dialer" to IconSlot.PHONE,
            "com.miui.dialer" to IconSlot.PHONE,
            // Mail
            "com.samsung.android.email.provider" to IconSlot.MAIL,
            "com.microsoft.office.outlook" to IconSlot.MAIL,
            "com.yahoo.mobile.client.android.mail" to IconSlot.MAIL,
            "com.android.email" to IconSlot.MAIL,
            "com.google.android.email" to IconSlot.MAIL,
            // Gmail
            "com.google.android.gm" to IconSlot.GMAIL,
            // Photos
            "com.google.android.apps.photos" to IconSlot.PHOTOS,
            "com.sec.android.gallery3d" to IconSlot.PHOTOS,
            "com.miui.gallery" to IconSlot.PHOTOS,
            "com.coloros.gallery3d" to IconSlot.PHOTOS,
            "com.oneplus.gallery" to IconSlot.PHOTOS,
            "com.android.gallery3d" to IconSlot.PHOTOS,
            // Messages
            "com.google.android.apps.messaging" to IconSlot.MESSAGES,
            "com.samsung.android.messaging" to IconSlot.MESSAGES,
            "com.android.mms" to IconSlot.MESSAGES,
            "com.android.messaging" to IconSlot.MESSAGES,
            "com.coloros.mms" to IconSlot.MESSAGES,
            "com.miui.mms" to IconSlot.MESSAGES,
            // Music
            "com.google.android.apps.youtube.music" to IconSlot.MUSIC,
            "com.spotify.music" to IconSlot.MUSIC,
            "com.sec.android.app.music" to IconSlot.MUSIC,
            "com.apple.android.music" to IconSlot.MUSIC,
            "com.miui.player" to IconSlot.MUSIC,
            "com.google.android.music" to IconSlot.MUSIC,
            // Maps
            "com.google.android.apps.maps" to IconSlot.MAPS,
            "com.waze" to IconSlot.MAPS,
            // Clock
            "com.google.android.deskclock" to IconSlot.CLOCK,
            "com.android.deskclock" to IconSlot.CLOCK,
            "com.sec.android.app.clockpackage" to IconSlot.CLOCK,
            "com.coloros.alarmclock" to IconSlot.CLOCK,
            "com.oneplus.deskclock" to IconSlot.CLOCK,
            // Camera
            "com.google.android.GoogleCamera" to IconSlot.CAMERA,
            "com.android.camera" to IconSlot.CAMERA,
            "com.android.camera2" to IconSlot.CAMERA,
            "com.sec.android.app.camera" to IconSlot.CAMERA,
            "com.oplus.camera" to IconSlot.CAMERA,
            "com.oppo.camera" to IconSlot.CAMERA,
            "com.oneplus.camera" to IconSlot.CAMERA,
            // Settings
            "com.android.settings" to IconSlot.SETTINGS,
            "com.samsung.android.settings" to IconSlot.SETTINGS,
            // FaceTime / video calling
            "com.google.android.apps.meetings" to IconSlot.FACETIME,
            "com.google.android.apps.tachyon" to IconSlot.FACETIME,
            "us.zoom.videomeetings" to IconSlot.FACETIME,
            // Notes
            "com.google.android.keep" to IconSlot.NOTES,
            "com.samsung.android.app.notes" to IconSlot.NOTES,
            "com.miui.notes" to IconSlot.NOTES,
            "com.coloros.note" to IconSlot.NOTES,
            "com.evernote" to IconSlot.NOTES,
            // Reminders
            "com.google.android.apps.tasks" to IconSlot.REMINDERS,
            "com.samsung.android.app.reminder" to IconSlot.REMINDERS,
            "com.microsoft.todos" to IconSlot.REMINDERS,
            "com.todoist" to IconSlot.REMINDERS,
            // Files
            "com.google.android.apps.nbu.files" to IconSlot.FILES,
            "com.google.android.documentsui" to IconSlot.FILES,
            "com.android.documentsui" to IconSlot.FILES,
            "com.sec.android.app.myfiles" to IconSlot.FILES,
            "com.coloros.filemanager" to IconSlot.FILES,
            "com.mi.android.globalFileexplorer" to IconSlot.FILES,
            // Play Store
            "com.android.vending" to IconSlot.PLAY_STORE,
            // Wallet
            "com.google.android.apps.walletnfcrel" to IconSlot.WALLET,
            "com.samsung.android.spay" to IconSlot.WALLET,
            "com.paypal.android.p2pmobile" to IconSlot.WALLET,
            // Health
            "com.google.android.apps.fitness" to IconSlot.HEALTH,
            "com.google.android.apps.healthdata" to IconSlot.HEALTH,
            "com.sec.android.app.shealth" to IconSlot.HEALTH,
            "com.fitbit.FitbitMobile" to IconSlot.HEALTH,
            // YouTube
            "com.google.android.youtube" to IconSlot.YOUTUBE,
            // Instagram
            "com.instagram.android" to IconSlot.INSTAGRAM,
            // Chrome
            "com.android.chrome" to IconSlot.CHROME,
            "com.chrome.beta" to IconSlot.CHROME,
            "com.chrome.dev" to IconSlot.CHROME,
            // Calendar
            "com.google.android.calendar" to IconSlot.CALENDAR,
            "com.android.calendar" to IconSlot.CALENDAR,
            "com.samsung.android.calendar" to IconSlot.CALENDAR,
            "com.coloros.calendar" to IconSlot.CALENDAR,
            "com.oneplus.calendar" to IconSlot.CALENDAR,
            // Weather
            "com.google.android.apps.weather" to IconSlot.WEATHER,
            "com.sec.android.daemonapp" to IconSlot.WEATHER,
            "com.coloros.weather2" to IconSlot.WEATHER,
            "com.miui.weather2" to IconSlot.WEATHER,
            "com.accuweather.android" to IconSlot.WEATHER,
            "com.weather.Weather" to IconSlot.WEATHER,
            // Contacts
            "com.google.android.contacts" to IconSlot.CONTACTS,
            "com.android.contacts" to IconSlot.CONTACTS,
            "com.samsung.android.app.contacts" to IconSlot.CONTACTS,
            "com.coloros.contacts" to IconSlot.CONTACTS,
            "com.oneplus.contacts" to IconSlot.CONTACTS,
            // Calculator
            "com.google.android.calculator" to IconSlot.CALCULATOR,
            "com.android.calculator2" to IconSlot.CALCULATOR,
            "com.sec.android.app.popupcalculator" to IconSlot.CALCULATOR,
            "com.miui.calculator" to IconSlot.CALCULATOR,
            "com.coloros.calculator" to IconSlot.CALCULATOR,
            "com.oneplus.calculator" to IconSlot.CALCULATOR,
            // Home
            "com.google.android.apps.chromecast.app" to IconSlot.HOME,
            "com.samsung.android.oneconnect" to IconSlot.HOME,
            "com.xiaomi.smarthome" to IconSlot.HOME,
        )
    }
}

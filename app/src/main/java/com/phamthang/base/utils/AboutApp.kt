package com.phamthang.base.utils

import android.app.Activity
import android.content.Intent
import androidx.core.app.ShareCompat
import androidx.core.net.toUri
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import com.phamthang.base.R
import com.phamthang.base.extention.toast
import com.phamthang.launcher.R as LauncherR

fun Activity.shareApp() {
    AppOpenManager.getInstance().disableAppResumeWithActivity(javaClass)
    ShareCompat.IntentBuilder.from(this)
        .setType("text/plain")
        .setChooserTitle(getString(R.string.label_share))
        .setText("http://play.google.com/store/apps/details?id=" + this.packageName)
        .startChooser()
}

fun Activity.policy() {
    AppOpenManager.getInstance().disableAppResumeWithActivity(javaClass)
    val url = "https://amazic.net/Privacy-Policy-ASA314VoiceLock.html"
    val i = Intent(Intent.ACTION_VIEW)
    i.data = url.toUri()
    // Máy không có trình duyệt thì báo ngắn thay vì crash.
    runCatching { startActivity(i) }
        .onFailure { toast(getString(LauncherR.string.launcher_open_failed)) }
}
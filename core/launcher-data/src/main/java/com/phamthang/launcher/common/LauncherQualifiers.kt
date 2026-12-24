package com.phamthang.launcher.common

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class LauncherGson

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class LauncherHttpClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class LauncherThemeBaseUrl

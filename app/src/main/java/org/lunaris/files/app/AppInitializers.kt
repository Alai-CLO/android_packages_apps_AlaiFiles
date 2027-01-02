/*
 * Copyright (c) 2020 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package org.lunaris.files.app

import android.os.AsyncTask
import android.os.Build
import android.webkit.WebView
import androidx.core.content.edit
import jcifs.context.SingletonContext
import org.lunaris.files.BuildConfig
import org.lunaris.files.R
import org.lunaris.files.coil.initializeCoil
import org.lunaris.files.filejob.fileJobNotificationTemplate
import org.lunaris.files.ftpserver.ftpServerServiceNotificationTemplate
import org.lunaris.files.hiddenapi.HiddenApi
import org.lunaris.files.provider.FileSystemProviders
import org.lunaris.files.settings.Settings
import org.lunaris.files.storage.FtpServerAuthenticator
import org.lunaris.files.storage.SftpServerAuthenticator
import org.lunaris.files.storage.SmbServerAuthenticator
import org.lunaris.files.storage.StorageVolumeListLiveData
import org.lunaris.files.storage.WebDavServerAuthenticator
import org.lunaris.files.theme.ThemeMode
import org.lunaris.files.theme.custom.CustomThemeHelper
import org.lunaris.files.theme.night.NightMode
import org.lunaris.files.theme.night.NightModeHelper
import java.util.Properties
import org.lunaris.files.provider.ftp.client.Client as FtpClient
import org.lunaris.files.provider.sftp.client.Client as SftpClient
import org.lunaris.files.provider.smb.client.Client as SmbClient
import org.lunaris.files.provider.webdav.client.Client as WebDavClient

val appInitializers = listOf(
    ::disableHiddenApiChecks,
    ::initializeWebViewDebugging,
    ::initializeCoil,
    ::initializeFileSystemProviders,
    ::upgradeApp,
    ::migrateLegacyThemeMode,
    ::initializeLiveDataObjects,
    ::initializeCustomTheme,
    ::initializeNightMode,
    ::createNotificationChannels,
    ::purgeExpiredRecycleBin
)

private fun disableHiddenApiChecks() {
    HiddenApi.disableHiddenApiChecks()
}

private fun initializeWebViewDebugging() {
    if (BuildConfig.DEBUG) {
        WebView.setWebContentsDebuggingEnabled(true)
    }
}

private fun initializeFileSystemProviders() {
    FileSystemProviders.install()
    FileSystemProviders.overflowWatchEvents = true
    // SingletonContext.init() calls NameServiceClientImpl.initCache() which connects to network.
    AsyncTask.THREAD_POOL_EXECUTOR.execute {
        SingletonContext.init(
            Properties().apply {
                setProperty("jcifs.netbios.cachePolicy", "0")
                setProperty("jcifs.smb.client.maxVersion", "SMB1")
            }
        )
    }
    FtpClient.authenticator = FtpServerAuthenticator
    SftpClient.authenticator = SftpServerAuthenticator
    SmbClient.authenticator = SmbServerAuthenticator
    WebDavClient.authenticator = WebDavServerAuthenticator
}

private fun migrateLegacyThemeMode() {
    val themeModeKey = application.getString(R.string.pref_key_theme_mode)
    if (defaultSharedPreferences.contains(themeModeKey)) {
        return
    }
    val nightModeKey = application.getString(R.string.pref_key_night_mode)
    val blackNightModeKey = application.getString(R.string.pref_key_black_night_mode)
    if (!defaultSharedPreferences.contains(nightModeKey)
        && !defaultSharedPreferences.contains(blackNightModeKey)) {
        return
    }
    val legacyNightMode = defaultSharedPreferences.getString(nightModeKey, null)?.toIntOrNull()
    val legacyBlackNightMode = defaultSharedPreferences.getBoolean(blackNightModeKey, false)
    val themeMode = when {
        legacyNightMode == NightMode.OFF.ordinal -> ThemeMode.LIGHT
        legacyNightMode == NightMode.ON.ordinal && legacyBlackNightMode -> ThemeMode.AMOLED
        legacyNightMode == NightMode.ON.ordinal -> ThemeMode.DARK
        else -> ThemeMode.SYSTEM
    }
    defaultSharedPreferences.edit {
        putString(themeModeKey, themeMode.ordinal.toString())
    }
}

private fun initializeLiveDataObjects() {
    // Force initialization of LiveData objects so that it won't happen on a background thread.
    StorageVolumeListLiveData.value
    Settings.FILE_LIST_DEFAULT_DIRECTORY.value
    Settings.THEME_MODE.value
    Settings.THEME_COLOR_MODE.value
    Settings.THEME_COLOR.value
}

private fun initializeCustomTheme() {
    CustomThemeHelper.initialize(application)
}

private fun initializeNightMode() {
    NightModeHelper.initialize(application)
}

private fun createNotificationChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        notificationManager.createNotificationChannels(
            listOf(
                backgroundActivityStartNotificationTemplate.channelTemplate,
                fileJobNotificationTemplate.channelTemplate,
                ftpServerServiceNotificationTemplate.channelTemplate
            ).map { it.create(application) }
        )
    }
}

private fun purgeExpiredRecycleBin() {
    AsyncTask.THREAD_POOL_EXECUTOR.execute {
        runCatching {
            org.lunaris.files.recyclebin.RecycleBinManager.purgeExpired(application)
        }
    }
}

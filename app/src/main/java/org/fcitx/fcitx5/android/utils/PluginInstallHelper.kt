/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2024 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import org.fcitx.fcitx5.android.BuildConfig
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.daemon.FcitxDaemon
import java.io.File

object PluginInstallHelper {

    private const val RIME_PLUGIN_PACKAGE = "com.aipinyin.ime.plugin.rime"
    private const val RIME_APK_ASSET = "plugins/rime.apk"

    // State: waiting for user to come back from install-permission settings
    private var pendingInstall = false
    // Track whether rime was not installed when we last checked (to detect fresh install)
    private var wasNotInstalled = false

    fun isRimeInstalled(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    RIME_PLUGIN_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(RIME_PLUGIN_PACKAGE, 0)
            }
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    private fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        }
    }

    private fun installApk(context: Context): Boolean {
        return try {
            val cacheDir = File(context.cacheDir, "plugins")
            cacheDir.mkdirs()
            val apkFile = File(cacheDir, "rime.apk")

            context.assets.open(RIME_APK_ASSET).use { input ->
                apkFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                apkFile
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Call from Activity.onCreate — shows dialog if RIME plugin is not installed.
     */
    fun ensureRimeInstalled(activity: Activity) {
        if (isRimeInstalled(activity)) return
        wasNotInstalled = true

        AlertDialog.Builder(activity)
            .setTitle(R.string.rime_plugin_install_title)
            .setMessage(R.string.rime_plugin_install_message)
            .setCancelable(false)
            .setNegativeButton(R.string.rime_plugin_skip) { _, _ -> }
            .setPositiveButton(R.string.rime_plugin_install) { _, _ ->
                if (!canInstallPackages(activity)) {
                    // Need permission first — mark pending so onResume can continue
                    pendingInstall = true
                    openInstallPermissionSettings(activity)
                } else {
                    installApk(activity)
                }
            }
            .show()
    }

    /**
     * Call from Activity.onResume — continues install after returning from permission settings,
     * and triggers fcitx sync when plugin was just installed.
     */
    fun onResume(activity: Activity) {
        // Check if plugin was just installed (user came back from installer)
        if (wasNotInstalled && isRimeInstalled(activity)) {
            wasNotInstalled = false
            pendingInstall = false
            Toast.makeText(activity, R.string.rime_installed_success, Toast.LENGTH_SHORT).show()
            // Trigger fcitx restart to sync the newly installed plugin
            FcitxDaemon.restartFcitx()
            return
        }

        if (!pendingInstall) return
        pendingInstall = false

        if (canInstallPackages(activity)) {
            // Permission granted, now install
            installApk(activity)
        } else {
            // User didn't grant permission
            Toast.makeText(activity, R.string.rime_install_permission_denied, Toast.LENGTH_LONG).show()
        }
    }
}

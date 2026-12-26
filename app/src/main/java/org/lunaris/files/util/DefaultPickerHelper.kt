/*
 * Copyright (c) 2026 Lunaris CLO
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package org.lunaris.files.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.lunaris.files.R

/**
 * Checks whether Lunaris Files is currently the system's default document picker
 * (`ACTION_OPEN_DOCUMENT`) and guides users on non-built ROMs where another app
 * such as DocumentsUI holds higher system intent priority.
 */
object DefaultPickerHelper {
    private const val PREFS_NAME = "lunaris_default_picker"
    private const val KEY_PROMPT_DISMISSED = "prompt_dismissed"
    private var promptShownThisSession = false

    private fun resolveDocumentPicker(context: Context) =
        context.packageManager.resolveActivity(
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            },
            PackageManager.MATCH_DEFAULT_ONLY
        )

    fun getCurrentDocumentPickerPackage(context: Context): String? {
        val resolved = resolveDocumentPicker(context) ?: return null
        val pkg = resolved.activityInfo?.packageName ?: return null
        // "android" means the resolver chooser will prompt the user on next pick.
        return if (pkg == "android") null else pkg
    }

    fun isDefaultDocumentPicker(context: Context): Boolean =
        getCurrentDocumentPickerPackage(context) == context.packageName

    fun getAppLabel(context: Context, packageName: String): String =
        runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)

    fun openAppDetailsSettings(context: Context, packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun maybeShowDefaultPickerPrompt(fragment: Fragment) {
        val context = fragment.context ?: return
        if (promptShownThisSession) {
            return
        }
        val resolved = resolveDocumentPicker(context) ?: return
        val currentPkg = resolved.activityInfo?.packageName ?: return
        if (currentPkg == "android" || currentPkg == context.packageName) {
            return
        }
        // When a system app (e.g. DocumentsUI) wins via manifest priority > 0 on a non-built ROM,
        // Android ignores user "Clear defaults" for sideloaded apps, so don't show a dead-end prompt.
        if (resolved.priority > 0) {
            return
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_PROMPT_DISMISSED, false)) {
            return
        }
        promptShownThisSession = true
        val currentLabel = getAppLabel(context, currentPkg)
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.default_picker_prompt_title)
            .setMessage(
                context.getString(R.string.default_picker_prompt_message, currentLabel)
            )
            .setPositiveButton(R.string.default_picker_prompt_open_settings) { _, _ ->
                openAppDetailsSettings(context, currentPkg)
            }
            .setNegativeButton(R.string.default_picker_prompt_not_now) { _, _ ->
                prefs.edit().putBoolean(KEY_PROMPT_DISMISSED, true).apply()
            }
            .show()
    }
}

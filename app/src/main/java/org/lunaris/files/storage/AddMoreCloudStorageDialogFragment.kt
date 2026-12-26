/*
 * Copyright (c) 2026 Lunaris CLO
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package org.lunaris.files.storage

import android.app.Dialog
import android.content.DialogInterface
import android.os.Bundle
import androidx.appcompat.app.AppCompatDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.lunaris.files.R
import org.lunaris.files.util.createIntent
import org.lunaris.files.util.finish
import org.lunaris.files.util.putArgs
import org.lunaris.files.util.startActivitySafe

class AddMoreCloudStorageDialogFragment : AppCompatDialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val options = listOf(
            R.string.storage_add_storage_google_drive to
                AddGoogleDriveActivity::class.createIntent().putArgs(AddGoogleDriveDialogFragment.Args()),
            R.string.storage_add_storage_webdav_cloud to
                EditWebDavServerActivity::class.createIntent().putArgs(
                    EditWebDavServerFragment.Args(preset = EditWebDavServerFragment.WebDavCloudPreset.KOOFR)
                ),
            R.string.storage_add_storage_s3 to
                AddS3Activity::class.createIntent().putArgs(AddS3DialogFragment.Args()),
            R.string.storage_add_storage_dropbox to
                AddDropboxActivity::class.createIntent().putArgs(AddDropboxDialogFragment.Args()),
            R.string.storage_add_storage_onedrive to
                AddOneDriveActivity::class.createIntent().putArgs(AddOneDriveDialogFragment.Args()),
            R.string.storage_add_storage_telegram to
                AddTelegramActivity::class.createIntent().putArgs(AddTelegramDialogFragment.Args()),
            R.string.cloud_backup_menu_item to null
        )
        val labels = options.map { getString(it.first) }.toTypedArray<CharSequence>()
        return MaterialAlertDialogBuilder(requireContext(), theme)
            .setTitle(R.string.cloud_more_storage_title)
            .setItems(labels) { _, which ->
                val intent = options[which].second
                if (intent != null) {
                    startActivitySafe(intent)
                    finish()
                } else {
                    CloudBackupDialogFragment().show(parentFragmentManager, "cloud_backup")
                }
            }
            .create()
    }

    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)
        finish()
    }
}

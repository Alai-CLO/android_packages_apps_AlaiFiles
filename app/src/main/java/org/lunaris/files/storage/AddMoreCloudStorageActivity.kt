/*
 * Copyright (c) 2026 Lunaris CLO
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package org.lunaris.files.storage

import android.os.Bundle
import androidx.fragment.app.commit
import org.lunaris.files.app.AppActivity

class AddMoreCloudStorageActivity : AppActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        findViewById<android.view.View>(android.R.id.content)
        if (savedInstanceState == null) {
            supportFragmentManager.commit { add(AddMoreCloudStorageDialogFragment(), null) }
        }
    }
}

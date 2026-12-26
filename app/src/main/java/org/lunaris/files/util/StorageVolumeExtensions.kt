package org.lunaris.files.util

import android.os.Environment
import android.os.storage.StorageVolume
import org.lunaris.files.compat.directoryCompat
import org.lunaris.files.compat.stateCompat

val StorageVolume.isMounted: Boolean
    get() = directoryCompat != null &&
        (stateCompat == Environment.MEDIA_MOUNTED ||
            stateCompat == Environment.MEDIA_MOUNTED_READ_ONLY)

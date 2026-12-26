/*
 * Copyright (c) 2023 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package org.lunaris.files.provider.archive

import android.content.Context
import java8.nio.file.Path
import org.lunaris.files.fileaction.ArchivePasswordDialogActivity
import org.lunaris.files.fileaction.ArchivePasswordDialogFragment
import org.lunaris.files.provider.common.UserAction
import org.lunaris.files.provider.common.UserActionRequiredException
import org.lunaris.files.util.createIntent
import org.lunaris.files.util.putArgs
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume

class ArchivePasswordRequiredException(
    private val file: Path,
    private val reason: String?
) :
    UserActionRequiredException(file.toString(), null, reason) {

    override fun getUserAction(continuation: Continuation<Boolean>, context: Context): UserAction {
        val isIncorrect = reason?.contains("Incorrect", ignoreCase = true) == true ||
            reason?.contains("Wrong", ignoreCase = true) == true
        return UserAction(
            ArchivePasswordDialogActivity::class.createIntent().putArgs(
                ArchivePasswordDialogFragment.Args(file, isIncorrect) { continuation.resume(it) }
            ), ArchivePasswordDialogFragment.getTitle(context),
            ArchivePasswordDialogFragment.getMessage(file, context)
        )
    }
}

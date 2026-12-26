/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package org.lunaris.files.fileproperties.permission

import android.os.Bundle
import org.lunaris.files.R
import org.lunaris.files.file.FileItem
import org.lunaris.files.fileproperties.FilePropertiesFileViewModel
import org.lunaris.files.fileproperties.FilePropertiesTabFragment
import org.lunaris.files.provider.common.PosixFileAttributes
import org.lunaris.files.provider.common.PosixPrincipal
import org.lunaris.files.provider.common.toInt
import org.lunaris.files.provider.common.toModeString
import org.lunaris.files.util.Stateful
import org.lunaris.files.util.viewModels

class FilePropertiesPermissionTabFragment : FilePropertiesTabFragment() {
    private val viewModel by viewModels<FilePropertiesFileViewModel>({ requireParentFragment() })

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        viewModel.fileLiveData.observe(viewLifecycleOwner) { onFileChanged(it) }
    }

    override fun refresh() {
        viewModel.reload()
    }

    private fun onFileChanged(stateful: Stateful<FileItem>) {
        bindView(stateful) { file ->
            val attributes = file.attributes as PosixFileAttributes
            val owner = attributes.owner()
            addItemView(
                R.string.file_properties_permission_owner, getPrincipalText(owner), owner?.let {
                    { SetOwnerDialogFragment.show(file, this@FilePropertiesPermissionTabFragment) }
                }
            )
            val group = attributes.group()
            addItemView(
                R.string.file_properties_permission_group, getPrincipalText(group), group?.let {
                    { SetGroupDialogFragment.show(file, this@FilePropertiesPermissionTabFragment) }
                }
            )
            val mode = attributes.mode()
            addItemView(
                R.string.file_properties_permission_mode, if (mode != null) {
                    val modeString = mode.toModeString()
                    val summary = getString(
                        R.string.file_properties_permission_mode_format, modeString,
                        mode.toInt()
                    )
                    if (modeString.length >= 9) {
                        val ownerBits = modeString.substring(0, 3)
                        val groupBits = modeString.substring(3, 6)
                        val othersBits = modeString.substring(6, 9)
                        "$summary\n${getString(R.string.file_properties_permission_owner)}: $ownerBits  •  " +
                            "${getString(R.string.file_properties_permission_group)}: $groupBits  •  " +
                            "${getString(R.string.file_properties_permission_set_mode_others)}: $othersBits"
                    } else {
                        summary
                    }
                } else {
                    getString(R.string.unknown)
                }, if (mode != null && !attributes.isSymbolicLink) {
                    { SetModeDialogFragment.show(file, this@FilePropertiesPermissionTabFragment) }
                } else {
                    null
                }
            )
            val seLinuxContext = attributes.seLinuxContext()
            if (seLinuxContext != null) {
                addItemView(
                    R.string.file_properties_permission_selinux_context,
                    if (seLinuxContext.isNotEmpty()) {
                        seLinuxContext.toString()
                    } else {
                        getString(R.string.empty_placeholder)
                    }
                ) {
                    SetSeLinuxContextDialogFragment.show(
                        file, this@FilePropertiesPermissionTabFragment
                    )
                }
            }
        }
    }

    private fun getPrincipalText(principal: PosixPrincipal?) =
        if (principal != null) {
            if (principal.name != null) {
                getString(
                    R.string.file_properties_permission_principal_format, principal.name,
                    principal.id
                )
            } else {
                principal.id.toString()
            }
        } else {
            getString(R.string.unknown)
        }

    companion object {
        fun isAvailable(file: FileItem): Boolean {
            val attributes = file.attributes
            return attributes is PosixFileAttributes && (attributes.owner() != null
                || attributes.group() != null || attributes.mode() != null
                || attributes.seLinuxContext() != null)
        }
    }
}

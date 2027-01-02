/*
 * Copyright (c) 2026 Lunaris CLO
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package org.lunaris.files.theme

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.res.TypedArray
import android.graphics.Color
import android.util.AttributeSet
import android.view.View
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.StyleRes
import androidx.core.graphics.ColorUtils
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.google.android.material.card.MaterialCardView
import org.lunaris.files.R
import org.lunaris.files.compat.getColorCompat
import org.lunaris.files.settings.Settings
import org.lunaris.files.theme.custom.CustomThemeHelper
import org.lunaris.files.theme.custom.ThemeColorMode
import org.lunaris.files.util.dpToDimensionPixelSize
import org.lunaris.files.util.getColorByAttr
import org.lunaris.files.util.performTickHaptic
import org.lunaris.files.util.valueCompat

class LunarisThemePickerPreference : Preference {
    private var selectedMode: ThemeMode = ThemeMode.SYSTEM

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    constructor(context: Context, attrs: AttributeSet?, @AttrRes defStyleAttr: Int) : super(
        context, attrs, defStyleAttr
    )

    constructor(
        context: Context,
        attrs: AttributeSet?,
        @AttrRes defStyleAttr: Int,
        @StyleRes defStyleRes: Int
    ) : super(context, attrs, defStyleAttr, defStyleRes)

    init {
        layoutResource = R.layout.preference_lunaris_theme_picker
        isSelectable = false
    }

    override fun onGetDefaultValue(a: TypedArray, index: Int): Any? = a.getString(index)

    override fun onSetInitialValue(defaultValue: Any?) {
        val raw = getPersistedString(defaultValue as String?)?.toIntOrNull() ?: 0
        selectedMode = ThemeMode.entries.getOrElse(raw) { ThemeMode.SYSTEM }
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)

        val context = holder.itemView.context
        val primaryColor = context.getColorByAttr(androidx.appcompat.R.attr.colorPrimary)
        val onPrimaryColor = context.getColorByAttr(com.google.android.material.R.attr.colorOnPrimary)
        val onSurfaceVariantColor =
            context.getColorByAttr(com.google.android.material.R.attr.colorOnSurfaceVariant)

        val modeButtons = listOf(
            ThemeMode.SYSTEM to holder.findViewById(R.id.themeSystemButton) as TextView,
            ThemeMode.LIGHT to holder.findViewById(R.id.themeLightButton) as TextView,
            ThemeMode.DARK to holder.findViewById(R.id.themeDarkButton) as TextView,
            ThemeMode.AMOLED to holder.findViewById(R.id.themeAmoledButton) as TextView
        )

        for ((mode, button) in modeButtons) {
            val isSelected = mode == selectedMode
            button.backgroundTintList = ColorStateList.valueOf(
                if (isSelected) primaryColor else Color.TRANSPARENT
            )
            button.setTextColor(if (isSelected) onPrimaryColor else onSurfaceVariantColor)
            button.setOnClickListener {
                if (mode != selectedMode) {
                    it.performTickHaptic()
                    selectedMode = mode
                    persistString(mode.ordinal.toString())
                    notifyChanged()
                }
            }
        }

        bindPreviewCard(holder, context)
    }

    private fun bindPreviewCard(holder: PreferenceViewHolder, context: Context) {
        val systemDark = (context.resources.configuration.uiMode
            and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val effectiveMode = when (selectedMode) {
            ThemeMode.SYSTEM -> if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT
            else -> selectedMode
        }

        val surfaceColor: Int
        val containerColor: Int
        val containerHighColor: Int
        val onSurfaceColor: Int
        val primaryColor: Int
        val primaryContainerColor: Int
        val onPrimaryContainerColor: Int
        val secondaryContainerColor: Int
        val onSecondaryContainerColor: Int
        val tertiaryContainerColor: Int
        val onTertiaryContainerColor: Int
        val outlineColor: Int

        val colorMode = Settings.THEME_COLOR_MODE.valueCompat
        val themeColor = Settings.THEME_COLOR.valueCompat
        val previewSurface: Int
        val previewContainer: Int
        val previewContainerHigh: Int
        val previewOnSurface: Int
        val previewPrimary: Int
        val previewPrimaryContainer: Int
        val previewOnPrimaryContainer: Int
        val previewSecondaryContainer: Int
        val previewOnSecondaryContainer: Int
        val previewTertiaryContainer: Int
        val previewOnTertiaryContainer: Int
        val previewOutline: Int

        if (colorMode != ThemeColorMode.DEFAULT) {
            val isDark = effectiveMode != ThemeMode.LIGHT
            val config = Configuration(context.resources.configuration).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    if (isDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            }
            val themedBase = android.view.ContextThemeWrapper(
                context.createConfigurationContext(config),
                R.style.Theme_MaterialFiles_Material3
            )
            val previewContext = CustomThemeHelper.wrapContextForPreview(
                themedBase, colorMode, themeColor
            )
            val useAmoled = effectiveMode == ThemeMode.AMOLED
            previewSurface = if (useAmoled) {
                context.getColorCompat(R.color.lunaris_amoled_surface)
            } else {
                previewContext.getColorByAttr(com.google.android.material.R.attr.colorSurface)
            }
            previewContainer = if (useAmoled) {
                Color.parseColor("#161619")
            } else {
                previewContext.getColorByAttr(
                    com.google.android.material.R.attr.colorSurfaceContainer
                )
            }
            previewContainerHigh = if (useAmoled) {
                Color.parseColor("#1F1F24")
            } else {
                previewContext.getColorByAttr(
                    com.google.android.material.R.attr.colorSurfaceContainerHigh
                )
            }
            previewOnSurface = previewContext.getColorByAttr(
                com.google.android.material.R.attr.colorOnSurface
            )
            previewPrimary = previewContext.getColorByAttr(androidx.appcompat.R.attr.colorPrimary)
            previewPrimaryContainer = previewContext.getColorByAttr(
                com.google.android.material.R.attr.colorPrimaryContainer
            )
            previewOnPrimaryContainer = previewContext.getColorByAttr(
                com.google.android.material.R.attr.colorOnPrimaryContainer
            )
            previewSecondaryContainer = previewContext.getColorByAttr(
                com.google.android.material.R.attr.colorSecondaryContainer
            )
            previewOnSecondaryContainer = previewContext.getColorByAttr(
                com.google.android.material.R.attr.colorOnSecondaryContainer
            )
            previewTertiaryContainer = previewContext.getColorByAttr(
                com.google.android.material.R.attr.colorTertiaryContainer
            )
            previewOnTertiaryContainer = previewContext.getColorByAttr(
                com.google.android.material.R.attr.colorOnTertiaryContainer
            )
            previewOutline = previewContext.getColorByAttr(
                com.google.android.material.R.attr.colorOutlineVariant
            )
            surfaceColor = previewSurface
            containerColor = previewContainer
            containerHighColor = previewContainerHigh
            onSurfaceColor = previewOnSurface
            primaryColor = previewPrimary
            primaryContainerColor = previewPrimaryContainer
            onPrimaryContainerColor = previewOnPrimaryContainer
            secondaryContainerColor = previewSecondaryContainer
            onSecondaryContainerColor = previewOnSecondaryContainer
            tertiaryContainerColor = previewTertiaryContainer
            onTertiaryContainerColor = previewOnTertiaryContainer
            outlineColor = previewOutline
        } else when (effectiveMode) {
            ThemeMode.LIGHT -> {
                surfaceColor = context.getColorCompat(R.color.lunaris_light_surface)
                containerColor = context.getColorCompat(R.color.lunaris_light_surface_container)
                containerHighColor =
                    context.getColorCompat(R.color.lunaris_light_surface_container_high)
                onSurfaceColor = context.getColorCompat(R.color.lunaris_light_on_surface)
                primaryColor = context.getColorCompat(R.color.lunaris_light_primary)
                primaryContainerColor =
                    context.getColorCompat(R.color.lunaris_light_primary_container)
                onPrimaryContainerColor =
                    context.getColorCompat(R.color.lunaris_light_on_primary_container)
                secondaryContainerColor =
                    context.getColorCompat(R.color.lunaris_light_secondary_container)
                onSecondaryContainerColor =
                    context.getColorCompat(R.color.lunaris_light_on_secondary_container)
                tertiaryContainerColor =
                    context.getColorCompat(R.color.lunaris_light_tertiary_container)
                onTertiaryContainerColor =
                    context.getColorCompat(R.color.lunaris_light_on_tertiary_container)
                outlineColor = context.getColorCompat(R.color.lunaris_light_outline_variant)
            }
            ThemeMode.AMOLED -> {
                surfaceColor = context.getColorCompat(R.color.lunaris_amoled_surface)
                containerColor = context.getColorCompat(R.color.lunaris_amoled_surface_container)
                containerHighColor =
                    context.getColorCompat(R.color.lunaris_amoled_surface_container_high)
                onSurfaceColor = context.getColorCompat(R.color.lunaris_amoled_on_surface)
                primaryColor = context.getColorCompat(R.color.lunaris_amoled_primary)
                primaryContainerColor =
                    context.getColorCompat(R.color.lunaris_amoled_primary_container)
                onPrimaryContainerColor =
                    context.getColorCompat(R.color.lunaris_amoled_on_primary_container)
                secondaryContainerColor =
                    context.getColorCompat(R.color.lunaris_amoled_secondary_container)
                onSecondaryContainerColor =
                    context.getColorCompat(R.color.lunaris_amoled_on_secondary_container)
                tertiaryContainerColor =
                    context.getColorCompat(R.color.lunaris_amoled_tertiary_container)
                onTertiaryContainerColor =
                    context.getColorCompat(R.color.lunaris_amoled_on_tertiary_container)
                outlineColor = context.getColorCompat(R.color.lunaris_amoled_outline_variant)
            }
            else -> {
                surfaceColor = context.getColorCompat(R.color.lunaris_dark_surface)
                containerColor = context.getColorCompat(R.color.lunaris_dark_surface_container)
                containerHighColor =
                    context.getColorCompat(R.color.lunaris_dark_surface_container_high)
                onSurfaceColor = context.getColorCompat(R.color.lunaris_dark_on_surface)
                primaryColor = context.getColorCompat(R.color.lunaris_dark_primary)
                primaryContainerColor =
                    context.getColorCompat(R.color.lunaris_dark_primary_container)
                onPrimaryContainerColor =
                    context.getColorCompat(R.color.lunaris_dark_on_primary_container)
                secondaryContainerColor =
                    context.getColorCompat(R.color.lunaris_dark_secondary_container)
                onSecondaryContainerColor =
                    context.getColorCompat(R.color.lunaris_dark_on_secondary_container)
                tertiaryContainerColor =
                    context.getColorCompat(R.color.lunaris_dark_tertiary_container)
                onTertiaryContainerColor =
                    context.getColorCompat(R.color.lunaris_dark_on_tertiary_container)
                outlineColor = context.getColorCompat(R.color.lunaris_dark_outline_variant)
            }
        }

        val previewCard = holder.findViewById(R.id.previewCard) as MaterialCardView
        previewCard.setCardBackgroundColor(surfaceColor)
        previewCard.strokeColor = outlineColor
        previewCard.strokeWidth = context.dpToDimensionPixelSize(1)

        (holder.findViewById(R.id.previewAccentDot) as View).backgroundTintList =
            ColorStateList.valueOf(primaryColor)
        (holder.findViewById(R.id.previewTitleText) as TextView).setTextColor(onSurfaceColor)
        (holder.findViewById(R.id.previewModeBadge) as TextView).apply {
            setText(selectedMode.labelRes)
            setTextColor(onPrimaryContainerColor)
            backgroundTintList = ColorStateList.valueOf(primaryContainerColor)
        }
        (holder.findViewById(R.id.previewSearchPill) as View).backgroundTintList =
            ColorStateList.valueOf(containerHighColor)

        (holder.findViewById(R.id.previewTilePrimary) as View).backgroundTintList =
            ColorStateList.valueOf(containerColor)
        (holder.findViewById(R.id.previewTilePrimaryDot) as View).backgroundTintList =
            ColorStateList.valueOf(primaryColor)
        (holder.findViewById(R.id.previewTilePrimaryBar) as View).backgroundTintList =
            ColorStateList.valueOf(ColorUtils.setAlphaComponent(primaryColor, 110))

        (holder.findViewById(R.id.previewTileSecondary) as View).backgroundTintList =
            ColorStateList.valueOf(secondaryContainerColor)
        (holder.findViewById(R.id.previewTileSecondaryDot) as View).backgroundTintList =
            ColorStateList.valueOf(onSecondaryContainerColor)
        (holder.findViewById(R.id.previewTileSecondaryBar) as View).backgroundTintList =
            ColorStateList.valueOf(ColorUtils.setAlphaComponent(onSecondaryContainerColor, 110))

        (holder.findViewById(R.id.previewTileTertiary) as View).backgroundTintList =
            ColorStateList.valueOf(tertiaryContainerColor)
        (holder.findViewById(R.id.previewTileTertiaryDot) as View).backgroundTintList =
            ColorStateList.valueOf(onTertiaryContainerColor)
        (holder.findViewById(R.id.previewTileTertiaryBar) as View).backgroundTintList =
            ColorStateList.valueOf(ColorUtils.setAlphaComponent(onTertiaryContainerColor, 110))
    }
}

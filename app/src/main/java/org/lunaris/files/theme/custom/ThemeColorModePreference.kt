/*
 * Copyright (c) 2026 Alai CLO
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package org.lunaris.files.theme.custom

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.TypedArray
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.StyleRes
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.google.android.material.color.DynamicColors
import org.lunaris.files.R
import org.lunaris.files.compat.getColorCompat
import org.lunaris.files.settings.Settings
import org.lunaris.files.util.dpToDimensionPixelSize
import org.lunaris.files.util.getColorByAttr
import org.lunaris.files.util.performTickHaptic
import org.lunaris.files.util.valueCompat

class ThemeColorModePreference : Preference {
    private var selectedMode: ThemeColorMode = ThemeColorMode.DEFAULT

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
        layoutResource = R.layout.preference_lunaris_color_picker
        isSelectable = false
    }

    override fun onGetDefaultValue(a: TypedArray, index: Int): Any? = a.getString(index)

    override fun onSetInitialValue(defaultValue: Any?) {
        val raw = getPersistedString(defaultValue as String?)?.toIntOrNull() ?: 0
        selectedMode = ThemeColorMode.entries.getOrElse(raw) { ThemeColorMode.DEFAULT }
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)

        val context = holder.itemView.context
        val dynamicAvailable = DynamicColors.isDynamicColorAvailable()
        val primaryColor = context.getColorByAttr(androidx.appcompat.R.attr.colorPrimary)
        val onPrimaryColor =
            context.getColorByAttr(com.google.android.material.R.attr.colorOnPrimary)
        val onSurfaceVariantColor =
            context.getColorByAttr(com.google.android.material.R.attr.colorOnSurfaceVariant)
        val outlineVariantColor =
            context.getColorByAttr(com.google.android.material.R.attr.colorOutlineVariant)

        val modeButtons = listOf(
            ThemeColorMode.DEFAULT to holder.findViewById(R.id.colorModeDefaultButton) as TextView,
            ThemeColorMode.SYSTEM to holder.findViewById(R.id.colorModeSystemButton) as TextView,
            ThemeColorMode.CUSTOM to holder.findViewById(R.id.colorModeCustomButton) as TextView
        )

        for ((mode, button) in modeButtons) {
            val isSupported = mode == ThemeColorMode.DEFAULT || dynamicAvailable
            val isSelected = mode == selectedMode && isSupported
            button.isEnabled = isSupported
            button.alpha = if (isSupported) 1f else 0.42f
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

        val hintText = holder.findViewById(R.id.colorModeHintText) as TextView
        hintText.setText(
            when {
                !dynamicAvailable -> R.string.theme_color_dynamic_unavailable
                selectedMode == ThemeColorMode.SYSTEM -> R.string.theme_color_mode_system_summary
                selectedMode == ThemeColorMode.CUSTOM -> R.string.theme_color_mode_custom_summary
                else -> R.string.theme_color_mode_default_summary
            }
        )

        val swatchesScroll = holder.findViewById(R.id.colorSwatchesScroll)
        val swatchesRow = holder.findViewById(R.id.colorSwatchesRow) as LinearLayout
        val showSwatches = selectedMode == ThemeColorMode.CUSTOM && dynamicAvailable
        swatchesScroll?.isVisible = showSwatches
        if (!showSwatches) {
            return
        }

        val selectedColor = Settings.THEME_COLOR.valueCompat
        val swatchSize = context.dpToDimensionPixelSize(42)
        val ringStroke = context.dpToDimensionPixelSize(2)
        val itemGap = context.dpToDimensionPixelSize(10)
        val checkSize = context.dpToDimensionPixelSize(20)
        val prefKey = context.getString(R.string.pref_key_theme_color)
        val prefs = preferenceManager.sharedPreferences

        swatchesRow.removeAllViews()
        for ((index, themeColor) in ThemeColor.entries.withIndex()) {
            val colorInt = context.getColorCompat(themeColor.resourceId)
            val isSelected = themeColor == selectedColor

            val container = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(swatchSize, swatchSize).apply {
                    if (index > 0) {
                        marginStart = itemGap
                    }
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(colorInt)
                    setStroke(
                        ringStroke,
                        if (isSelected) primaryColor else outlineVariantColor
                    )
                }
                isClickable = true
                isFocusable = true
                contentDescription = themeColor.name.replace('_', ' ').lowercase()
                setOnClickListener {
                    if (themeColor != Settings.THEME_COLOR.valueCompat) {
                        it.performTickHaptic()
                        prefs?.edit {
                            putString(prefKey, themeColor.ordinal.toString())
                        }
                    }
                }
            }

            if (isSelected) {
                val checkIcon = ImageView(context).apply {
                    setImageResource(R.drawable.check_icon_control_normal_24dp)
                    val isLight = ColorUtils.calculateLuminance(colorInt) > 0.5
                    imageTintList = ColorStateList.valueOf(if (isLight) Color.BLACK else Color.WHITE)
                    layoutParams = FrameLayout.LayoutParams(checkSize, checkSize, Gravity.CENTER)
                }
                container.addView(checkIcon)
            }

            swatchesRow.addView(container)
        }
    }
}

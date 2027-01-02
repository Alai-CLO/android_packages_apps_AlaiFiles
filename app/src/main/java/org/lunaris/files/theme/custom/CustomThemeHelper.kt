/*
 * Copyright (c) 2019 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * Copyright (c) 2026 Alai CLO
 * All Rights Reserved.
 */

package org.lunaris.files.theme.custom

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.annotation.StyleRes
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import org.lunaris.files.R
import org.lunaris.files.compat.getColorCompat
import org.lunaris.files.compat.recreateCompat
import org.lunaris.files.compat.setThemeCompat
import org.lunaris.files.compat.themeResIdCompat
import org.lunaris.files.settings.Settings
import org.lunaris.files.theme.ThemeMode
import org.lunaris.files.theme.night.NightModeHelper
import org.lunaris.files.util.SimpleActivityLifecycleCallbacks
import org.lunaris.files.util.valueCompat

object CustomThemeHelper {
    private data class AppliedTheme(
        @StyleRes val baseThemeRes: Int,
        @StyleRes val customThemeRes: Int,
        val colorMode: ThemeColorMode,
        val themeColor: ThemeColor,
        val isAmoled: Boolean
    )

    private val activityThemes = mutableMapOf<Activity, AppliedTheme>()

    fun initialize(application: Application) {
        application.registerActivityLifecycleCallbacks(object : SimpleActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                check(activityThemes.containsKey(activity)) {
                    "Activity must extend AppActivity: $activity"
                }
            }

            override fun onActivityDestroyed(activity: Activity) {
                activityThemes.remove(activity)
            }
        })
    }

    fun apply(activity: Activity) {
        val baseThemeRes = activity.themeResIdCompat
        val customThemeRes = getCustomThemeRes(baseThemeRes, activity)
        val colorMode = Settings.THEME_COLOR_MODE.valueCompat
        val themeColor = Settings.THEME_COLOR.valueCompat
        val isAmoled = Settings.THEME_MODE.valueCompat == ThemeMode.AMOLED
        val inNightMode = (activity as? AppCompatActivity)?.let {
            NightModeHelper.isInNightMode(it)
        } ?: false
        val isTranslucent = isTranslucentTheme(baseThemeRes, activity)

        activityThemes[activity] = AppliedTheme(
            baseThemeRes = baseThemeRes,
            customThemeRes = customThemeRes,
            colorMode = colorMode,
            themeColor = themeColor,
            isAmoled = isAmoled
        )
        activity.setThemeCompat(customThemeRes)

        if (!DynamicColors.isDynamicColorAvailable()) {
            return
        }

        val appliedDynamic = when (colorMode) {
            ThemeColorMode.DEFAULT -> false
            ThemeColorMode.SYSTEM -> {
                DynamicColors.applyToActivityIfAvailable(
                    activity,
                    DynamicColorsOptions.Builder()
                        .setThemeOverlay(R.style.ThemeOverlay_Lunaris_DynamicColors)
                        .build()
                )
                true
            }
            ThemeColorMode.CUSTOM -> {
                val seedColor = activity.getColorCompat(themeColor.resourceId)
                DynamicColors.applyToActivityIfAvailable(
                    activity,
                    DynamicColorsOptions.Builder()
                        .setContentBasedSource(seedColor)
                        .build()
                )
                // Content-based ColorResourcesOverride populates @color/material_personalized_color_*
                // rather than @android:color/system_*, so apply PersonalizedColors (not DynamicColors).
                activity.theme.applyStyle(R.style.ThemeOverlay_Lunaris_PersonalizedColors, true)
                true
            }
        }

        if (appliedDynamic && isAmoled && inNightMode) {
            activity.theme.applyStyle(R.style.ThemeOverlay_Lunaris_AmoledSurfaces, true)
            if (!isTranslucent) {
                activity.theme.applyStyle(R.style.ThemeOverlay_Lunaris_AmoledBackground, true)
            }
        }
    }

    fun sync() {
        val colorMode = Settings.THEME_COLOR_MODE.valueCompat
        val themeColor = Settings.THEME_COLOR.valueCompat
        val isAmoled = Settings.THEME_MODE.valueCompat == ThemeMode.AMOLED

        for ((activity, applied) in activityThemes.toList()) {
            val customThemeRes = getCustomThemeRes(applied.baseThemeRes, activity)
            val themeResChanged = applied.customThemeRes != customThemeRes
            val colorChanged = applied.colorMode != colorMode ||
                (colorMode == ThemeColorMode.CUSTOM && applied.themeColor != themeColor)
            val amoledChanged = applied.isAmoled != isAmoled

            if (!themeResChanged && !colorChanged && !amoledChanged) {
                continue
            }
            // Ignore ".Amoled" theme changes when not in night mode.
            if (!colorChanged && !NightModeHelper.isInNightMode(activity as AppCompatActivity)
                && isAmoledThemeChange(applied.customThemeRes, customThemeRes, activity)) {
                continue
            }
            if (activity is OnThemeChangedListener) {
                activity.onThemeChanged(customThemeRes)
            } else {
                activity.recreateCompat()
            }
        }
    }

    fun wrapContextForPreview(
        context: Context,
        colorMode: ThemeColorMode,
        themeColor: ThemeColor
    ): Context {
        if (!DynamicColors.isDynamicColorAvailable()) {
            return context
        }
        return when (colorMode) {
            ThemeColorMode.DEFAULT -> context
            ThemeColorMode.SYSTEM -> DynamicColors.wrapContextIfAvailable(
                context,
                R.style.ThemeOverlay_Lunaris_DynamicColors
            )
            ThemeColorMode.CUSTOM -> {
                val seedColor = context.getColorCompat(themeColor.resourceId)
                val wrapped = DynamicColors.wrapContextIfAvailable(
                    context,
                    DynamicColorsOptions.Builder()
                        .setThemeOverlay(R.style.ThemeOverlay_Lunaris_PersonalizedColors)
                        .setContentBasedSource(seedColor)
                        .build()
                )
                wrapped.theme.applyStyle(R.style.ThemeOverlay_Lunaris_PersonalizedColors, true)
                wrapped
            }
        }
    }

    private fun getCustomThemeRes(@StyleRes baseThemeRes: Int, context: Context): Int {
        val resources = context.resources
        val baseThemeName = resources.getResourceName(baseThemeRes)
        val defaultThemeName = resources.getResourceEntryName(R.style.Theme_MaterialFiles)
        val material3ThemeName =
            resources.getResourceEntryName(R.style.Theme_MaterialFiles_Material3)
        val isAmoled = Settings.THEME_MODE.valueCompat == ThemeMode.AMOLED
        val customThemeName = baseThemeName.replace(defaultThemeName, material3ThemeName) +
            if (isAmoled) ".Amoled" else ""
        return resources.getIdentifier(customThemeName, null, null)
    }

    private fun isTranslucentTheme(@StyleRes themeRes: Int, context: Context): Boolean =
        context.resources.getResourceName(themeRes).contains(".Translucent")

    private fun isAmoledThemeChange(
        @StyleRes themeRes1: Int,
        @StyleRes themeRes2: Int,
        context: Context
    ): Boolean {
        val resources = context.resources
        val themeName1 = resources.getResourceName(themeRes1)
        val themeName2 = resources.getResourceName(themeRes2)
        return themeName1 == "$themeName2.Amoled" || themeName2 == "$themeName1.Amoled"
    }

    interface OnThemeChangedListener {
        fun onThemeChanged(@StyleRes theme: Int)
    }
}

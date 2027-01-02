/*
 * Copyright (c) 2026 Alai CLO
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package org.lunaris.files.theme.custom

import androidx.annotation.StringRes
import org.lunaris.files.R

enum class ThemeColorMode(
    @StringRes val labelRes: Int
) {
    DEFAULT(R.string.theme_color_mode_default),
    SYSTEM(R.string.theme_color_mode_system),
    CUSTOM(R.string.theme_color_mode_custom)
}

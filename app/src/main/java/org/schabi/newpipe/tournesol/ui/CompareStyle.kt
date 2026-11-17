package org.schabi.newpipe.tournesol.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.colorResource
import org.schabi.newpipe.R

internal val LocalCompareScale = staticCompositionLocalOf { 1f }

@Composable
internal fun shadedAccent(accent: Color): Color {
    return colorResource(R.color.tournesol_accent_shade).compositeOver(accent)
}

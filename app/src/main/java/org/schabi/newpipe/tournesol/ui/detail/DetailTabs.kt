package org.schabi.newpipe.tournesol.ui.detail

import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableWrapper
import androidx.appcompat.content.res.AppCompatResources
import org.schabi.newpipe.R
import org.schabi.newpipe.settings.tabs.Tab
import org.schabi.newpipe.settings.tabs.TabsJsonHelper

internal object DetailTabs {
    fun isTournesolDefaultTab(prefs: SharedPreferences, defaultTabKey: String): Boolean = prefs.getString(defaultTabKey, TabsJsonHelper.DEFAULT_TAB_VALUE) == Tab.Type.TOURNESOL.name

    fun untintedLogo(context: Context): Drawable? = AppCompatResources.getDrawable(context, R.drawable.logo_small)?.let { logo ->
        object : DrawableWrapper(logo) {
            override fun setTintList(tint: ColorStateList?) = Unit
        }
    }
}

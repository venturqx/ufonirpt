package org.schabi.newpipe.settings.tabs

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.fragment.app.Fragment
import org.schabi.newpipe.R
import org.schabi.newpipe.fragments.manifesto.ManifestoFragment

internal class ManifestoTab : Tab() {
    override fun getTabId(): Int = 27

    override fun getTabName(context: Context): String = context.getString(R.string.manifesto_tab_description)

    @DrawableRes
    override fun getTabIconRes(context: Context): Int = R.drawable.ic_campaign

    override fun getFragment(context: Context): Fragment = ManifestoFragment()
}

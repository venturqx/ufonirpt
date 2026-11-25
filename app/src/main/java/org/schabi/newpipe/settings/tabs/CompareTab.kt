package org.schabi.newpipe.settings.tabs

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.fragment.app.Fragment
import org.schabi.newpipe.R
import org.schabi.newpipe.tournesol.ui.compare.CompareFragment

internal class CompareTab : Tab() {
    override fun getTabId(): Int = 26

    override fun getTabName(context: Context): String = context.getString(R.string.compare_title)

    @DrawableRes
    override fun getTabIconRes(context: Context): Int = R.drawable.ic_shuffle

    override fun getFragment(context: Context): Fragment = CompareFragment.getInstance(null)
}

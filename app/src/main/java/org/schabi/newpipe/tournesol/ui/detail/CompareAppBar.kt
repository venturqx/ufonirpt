package org.schabi.newpipe.tournesol.ui.detail

import android.view.View
import androidx.core.view.children
import com.google.android.material.appbar.AppBarLayout

internal object CompareAppBar {
    /**
     * Adjust the AppBar's collapse range when the compare tab is active.
     * The allowed collapse equals the content overflow (content height minus
     * the visible area when the AppBar is fully expanded). AppBarLayout ends
     * its scroll range at the first child with
     * [AppBarLayout.LayoutParams.SCROLL_FLAG_EXIT_UNTIL_COLLAPSED], so only the
     * child where the overflow budget runs out gets that flag, with a
     * `minHeight` that limits how far it can collapse. If there is no overflow
     * the child is pinned.
     */
    fun applyLimits(appBar: AppBarLayout, coordinatorHeight: Int, contentHeight: Int) {
        val children = appBar.children.filter { it.layoutParams is AppBarLayout.LayoutParams }.toList()
        val limits = compareAppBarLimits(
            contentHeight = contentHeight,
            visibleHeight = coordinatorHeight - appBar.height,
            childHeights = children.map { it.height }
        ) ?: return

        children.zip(limits).forEach { (child, limit) ->
            when (limit) {
                AppBarChildLimit.Pinned -> setChildScroll(child, 0, 0)

                AppBarChildLimit.ScrollsAway -> setChildScroll(
                    child,
                    AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL,
                    0
                )

                is AppBarChildLimit.Collapsible -> setChildScroll(
                    child,
                    AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL or
                        AppBarLayout.LayoutParams.SCROLL_FLAG_EXIT_UNTIL_COLLAPSED,
                    limit.minimumHeight
                )
            }
        }
    }

    /**
     * Restore standard scroll flags on all AppBar children (used when
     * leaving the compare tab).
     */
    fun restore(appBar: AppBarLayout) {
        for (child in appBar.children) {
            setChildScroll(child, AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL, 0)
        }
    }

    private fun setChildScroll(child: View, scrollFlags: Int, minimumHeight: Int) {
        val lp = child.layoutParams as? AppBarLayout.LayoutParams ?: return
        if (child.minimumHeight != minimumHeight) {
            child.minimumHeight = minimumHeight
        }
        if (lp.scrollFlags != scrollFlags) {
            lp.scrollFlags = scrollFlags
            child.layoutParams = lp
        }
    }
}

internal sealed interface AppBarChildLimit {
    data object Pinned : AppBarChildLimit
    data object ScrollsAway : AppBarChildLimit
    data class Collapsible(val minimumHeight: Int) : AppBarChildLimit
}

internal fun compareAppBarLimits(
    contentHeight: Int,
    visibleHeight: Int,
    childHeights: List<Int>
): List<AppBarChildLimit>? {
    if (visibleHeight <= 0) return null

    var overflow = (contentHeight - visibleHeight).coerceAtLeast(0)
    return childHeights.map { height ->
        val limit = when {
            overflow == 0 || height <= 0 -> AppBarChildLimit.Pinned
            overflow > height -> AppBarChildLimit.ScrollsAway
            else -> AppBarChildLimit.Collapsible(height - overflow)
        }
        overflow -= height.coerceIn(0, overflow)
        limit
    }
}

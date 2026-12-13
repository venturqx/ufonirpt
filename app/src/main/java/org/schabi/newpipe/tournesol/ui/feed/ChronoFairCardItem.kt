package org.schabi.newpipe.tournesol.ui.feed

import android.annotation.SuppressLint
import android.view.View
import androidx.fragment.app.FragmentManager
import androidx.viewbinding.ViewBinding
import com.xwray.groupie.viewbinding.BindableItem
import org.schabi.newpipe.R
import org.schabi.newpipe.database.feed.model.FeedGroupEntity
import org.schabi.newpipe.databinding.FeedGroupCardGridItemBinding
import org.schabi.newpipe.databinding.FeedGroupCardItemBinding
import org.schabi.newpipe.local.feed.FeedFragment
import org.schabi.newpipe.local.subscription.FeedGroupIcon

class ChronoFairCardItem(
    val name: String,
    private val listViewMode: Boolean
) : BindableItem<ViewBinding>() {
    override fun getLayout(): Int = if (listViewMode) R.layout.feed_group_card_item else R.layout.feed_group_card_grid_item

    override fun getSpanSize(spanCount: Int, position: Int): Int = 1

    override fun isLongClickable(): Boolean = false

    override fun initializeViewBinding(view: View): ViewBinding = if (listViewMode) FeedGroupCardItemBinding.bind(view) else FeedGroupCardGridItemBinding.bind(view)

    override fun bind(viewBinding: ViewBinding, position: Int) {
        when (viewBinding) {
            is FeedGroupCardItemBinding -> {
                viewBinding.title.text = name
                viewBinding.icon.setImageResource(ICON.getDrawableRes())
            }

            is FeedGroupCardGridItemBinding -> {
                viewBinding.title.text = name
                viewBinding.icon.setImageResource(ICON.getDrawableRes())
            }
        }
    }

    @SuppressLint("CommitTransaction")
    fun open(fragmentManager: FragmentManager) {
        val fragment = FeedFragment.newInstance(FeedGroupEntity.GROUP_ALL_ID, name)
        FeedOrder.CHRONO_FAIR.putInto(fragment.requireArguments())
        fragmentManager.beginTransaction()
            .setCustomAnimations(
                R.animator.custom_fade_in,
                R.animator.custom_fade_out,
                R.animator.custom_fade_in,
                R.animator.custom_fade_out
            )
            .replace(R.id.fragment_holder, fragment)
            .addToBackStack(null)
            .commit()
    }

    private companion object {
        val ICON = FeedGroupIcon.PEOPLE
    }
}

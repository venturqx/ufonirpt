package org.schabi.newpipe.tournesol.ui.detail

import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.tournesol.TournesolHelper
import org.schabi.newpipe.tournesol.TournesolScoreCache

internal object ScoreBadge {
    fun showCached(scoreView: TextView?, logoView: View?, info: StreamInfo) {
        val cachedEntry = TournesolScoreCache.getEntry(info.originalUrl)
            ?: TournesolScoreCache.getEntry(info.url)
        if (cachedEntry != null) {
            show(scoreView, logoView, TournesolHelper.hasInsufficientReason(cachedEntry.unsafeReasons), cachedEntry.score)
        } else {
            scoreView?.visibility = View.GONE
            logoView?.visibility = View.GONE
        }
    }

    fun show(scoreView: TextView?, logoView: View?, hasInsufficientReason: Boolean, score: Long) {
        scoreView?.text = text(hasInsufficientReason, score)
        logoView?.isVisible = !hasInsufficientReason
        scoreView?.visibility = View.VISIBLE
    }

    fun text(hasInsufficientReason: Boolean, score: Long): String = if (hasInsufficientReason) "🌱 $score" else score.toString()
}

package org.schabi.newpipe.tournesol.ui.list

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.DynamicDrawableSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import org.schabi.newpipe.R
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.tournesol.TournesolHelper
import org.schabi.newpipe.tournesol.ui.findExtraCriterion
import org.schabi.newpipe.util.Localization

internal class StreamItemDetails(itemView: View, private val context: Context) {
    private val bestArrow: TextView? = itemView.findViewById(R.id.itemInlineBestArrow)
    private val bestIcon: ImageView? = itemView.findViewById(R.id.itemInlineBestIcon)
    private val worstArrow: TextView? = itemView.findViewById(R.id.itemInlineWorstArrow)
    private val worstIcon: ImageView? = itemView.findViewById(R.id.itemInlineWorstIcon)
    private val scoreColor = ContextCompat.getColor(context, R.color.tournesol_score)
    private val logo: Drawable? by lazy { ContextCompat.getDrawable(context, R.drawable.logo_small) }

    fun bind(detailsView: TextView, item: StreamInfoItem) {
        val details = detailLine(item, detailsView.textSize.toInt())
        if (details.isNotEmpty()) {
            detailsView.text = details
            detailsView.visibility = View.VISIBLE
        } else {
            detailsView.visibility = View.GONE
        }
        bindCriterion(bestArrow, bestIcon, criterionIcon(item.tournesolBestCriteria))
        bindCriterion(worstArrow, worstIcon, criterionIcon(item.tournesolWorstCriteria))
    }

    private fun detailLine(item: StreamInfoItem, iconSize: Int): SpannableStringBuilder {
        val sb = SpannableStringBuilder()
        val segments = detailSegments(
            item.tournesolScore,
            TournesolHelper.hasInsufficientReason(item.tournesolUnsafeReasons),
            Localization.compactRelativeTimeOrTextual(item.uploadDate, item.textualUploadDate),
            viewCountText(item),
            item.tournesolNComparisons
        )
        for (segment in segments) {
            if (sb.isNotEmpty()) {
                sb.append("  ")
            }
            when (segment) {
                is DetailSegment.Score -> appendScore(sb, segment, iconSize)
                is DetailSegment.Date -> sb.append("🕒️ ").append(segment.text)
                is DetailSegment.Views -> sb.append("👁️ ").append(segment.text)
                is DetailSegment.Comparisons -> sb.append("⚖️ ").append(segment.count.toString())
            }
        }
        return sb
    }

    private fun viewCountText(item: StreamInfoItem): String? = when {
        item.viewCount < 0 -> null
        item.streamType == StreamType.AUDIO_LIVE_STREAM -> Localization.listeningCount(context, item.viewCount)
        item.streamType == StreamType.LIVE_STREAM -> Localization.shortWatchingCount(context, item.viewCount)
        else -> Localization.shortCount(context, item.viewCount)
    }

    private fun appendScore(sb: SpannableStringBuilder, score: DetailSegment.Score, iconSize: Int) {
        if (score.insufficient) {
            sb.append("🌱 ")
        } else {
            appendLogo(sb, iconSize)
        }
        val start = sb.length
        sb.append(score.value.toString())
        sb.setSpan(ForegroundColorSpan(scoreColor), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(RelativeSizeSpan(SCORE_TEXT_SCALE), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun appendLogo(sb: SpannableStringBuilder, iconSize: Int) {
        val logo = logo ?: return
        logo.setBounds(0, 0, iconSize, iconSize)
        sb.append(" ")
        sb.setSpan(CenteredImageSpan(logo), sb.length - 1, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append(" ")
    }

    private fun bindCriterion(arrow: TextView?, icon: ImageView?, @DrawableRes iconRes: Int?) {
        if (arrow == null || icon == null) {
            return
        }
        if (iconRes != null) {
            icon.setImageResource(iconRes)
        }
        arrow.isVisible = iconRes != null
        icon.isVisible = iconRes != null
    }

    private class CenteredImageSpan(drawable: Drawable) : ImageSpan(drawable, DynamicDrawableSpan.ALIGN_BASELINE) {
        override fun draw(
            canvas: Canvas,
            text: CharSequence?,
            start: Int,
            end: Int,
            x: Float,
            top: Int,
            y: Int,
            bottom: Int,
            paint: Paint
        ) {
            val fm = paint.fontMetricsInt
            val textCenter = y + (fm.descent + fm.ascent) / 2
            canvas.save()
            canvas.translate(x, (textCenter - drawable.bounds.height() / 2).toFloat())
            drawable.draw(canvas)
            canvas.restore()
        }
    }

    private companion object {
        const val SCORE_TEXT_SCALE = 1.15f
    }
}

@DrawableRes
internal fun criterionIcon(criterion: String?): Int? = criterion?.let { findExtraCriterion(it)?.iconRes }

package org.schabi.newpipe.tournesol.ui.list

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.schabi.newpipe.R
import org.schabi.newpipe.tournesol.TournesolHelper
import org.schabi.newpipe.ui.components.items.Stream

internal fun hasTournesolBadges(stream: Stream): Boolean = stream.tournesolScore != null ||
    criterionIcon(stream.tournesolBestCriteria) != null ||
    criterionIcon(stream.tournesolWorstCriteria) != null

@Composable
internal fun TournesolScoreBadge(stream: Stream) {
    val score = stream.tournesolScore ?: return
    Row(
        modifier = Modifier.alpha(if (stream.tournesolUnsafeReasons.isNotEmpty()) 0.5f else 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (TournesolHelper.hasInsufficientReason(stream.tournesolUnsafeReasons)) {
            Text(text = "🌱", fontSize = 14.sp)
        } else {
            Image(
                painter = painterResource(R.drawable.logo_small),
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = score.toString(),
            fontSize = 15.sp,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            color = colorResource(R.color.tournesol_score)
        )
    }
}

@Composable
internal fun CriteriaBadge(stream: Stream) {
    val bestIcon = criterionIcon(stream.tournesolBestCriteria)
    val worstIcon = criterionIcon(stream.tournesolWorstCriteria)
    if (bestIcon == null && worstIcon == null) {
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.alpha(0.75f)
    ) {
        if (bestIcon != null) {
            Text(text = "▲", fontSize = 9.sp, color = Color(0xFF6B9E6F))
            Image(
                painter = painterResource(bestIcon),
                contentDescription = null,
                modifier = Modifier.size(12.dp)
            )
        }
        if (worstIcon != null) {
            Text(text = "▼", fontSize = 9.sp, color = Color(0xFFC07070))
            Image(
                painter = painterResource(worstIcon),
                contentDescription = null,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

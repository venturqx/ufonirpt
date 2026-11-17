package org.schabi.newpipe.tournesol.ui.lollipop

import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.schabi.newpipe.R
import org.schabi.newpipe.tournesol.COMPACT_MAIN_CRITERION_ID
import org.schabi.newpipe.tournesol.ui.compare.CompareCriterion
import org.schabi.newpipe.tournesol.ui.compare.EXTRA_CRITERIA
import org.schabi.newpipe.tournesol.ui.compare.shadedAccent

internal class LollipopDimension(
    val id: String,
    val painter: Painter,
    val color: Color
)

@Composable
internal fun lollipopDimension(criterion: CompareCriterion): LollipopDimension = LollipopDimension(
    id = criterion.id,
    painter = painterResource(criterion.iconRes),
    color = shadedAccent(LOLLIPOP_COLORS[criterion.id] ?: Color.White)
)

internal class LollipopHeadStyle(
    val metrics: LollipopHeadMetrics,
    val fillColor: Color,
    val labelPaint: AndroidPaint,
    val variant: LollipopHeadVariant
)

@Composable
internal fun lollipopHeadStyle(variant: LollipopHeadVariant, scale: Float = 1f): LollipopHeadStyle {
    val density = LocalDensity.current
    val metrics = with(density) {
        LollipopHeadMetrics(
            circleRadius = (14.dp * scale).toPx(),
            strokeWidth = (3.5.dp * scale).toPx(),
            iconSize = (18.dp * scale).toPx(),
            textSizePx = (10.sp * scale).toPx(),
            textGap = (6.dp * scale).toPx(),
            scale = scale
        )
    }
    val labelPaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            textAlign = AndroidPaint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    labelPaint.textSize = metrics.textSizePx
    return LollipopHeadStyle(
        metrics = metrics,
        fillColor = colorResource(R.color.tournesol_surface_band),
        labelPaint = labelPaint,
        variant = variant
    )
}

internal fun DrawScope.drawLollipopHead(
    center: Offset,
    dimension: LollipopDimension,
    state: LollipopHeadState,
    style: LollipopHeadStyle
) {
    val metrics = style.metrics
    val color = dimension.color
    val lightSurface = style.fillColor.luminance() > 0.5f
    val ringAlpha = state.ringAlpha(lightSurface)
    // Selected outer ring (drawn first so head circle overdraws inner half,
    // leaving a halo flush with the border outer edge)
    if (state.hasHalo(style.variant)) {
        drawCircle(
            color = color.copy(alpha = (160f / 255f) * ringAlpha),
            radius = metrics.circleRadius + (3.dp * metrics.scale).toPx(),
            center = center,
            style = Stroke(width = (4.dp * metrics.scale).toPx())
        )
    }
    drawCircle(
        color = style.fillColor,
        radius = metrics.circleRadius,
        center = center
    )
    drawCircle(
        color = color.copy(alpha = ringAlpha),
        radius = metrics.circleRadius,
        center = center,
        style = Stroke(width = metrics.strokeWidth)
    )

    drawLollipopIcon(center, dimension, state.iconAlpha(lightSurface, style.variant), metrics)

    style.labelPaint.color = color.copy(alpha = ringAlpha).toArgb()
    val txt = state.score.toString()
    val labelY = metrics.labelY(center.y, state.score, style.variant)
    drawContext.canvas.nativeCanvas.drawText(txt, center.x, labelY, style.labelPaint)

    if (state.submitted) {
        drawSubmittedBadge(center, style)
    }
}

private fun DrawScope.drawLollipopIcon(
    center: Offset,
    dimension: LollipopDimension,
    iconAlpha: Float,
    metrics: LollipopHeadMetrics
) {
    val fit = LollipopIconFit.of(dimension.id)
    val half = metrics.iconHalfSize(fit)
    val iconOffsetY = if (fit.nudgedDown) (1.dp * metrics.scale).toPx() else 0f
    translate(left = center.x - half, top = center.y - half + iconOffsetY) {
        with(dimension.painter) {
            draw(size = Size(half * 2f, half * 2f), alpha = iconAlpha)
        }
    }
}

private fun DrawScope.drawSubmittedBadge(center: Offset, style: LollipopHeadStyle) {
    val circleRadius = style.metrics.circleRadius
    val scale = style.metrics.scale
    val badgeRadius = (5.dp * scale).toPx()
    val badgeCenter = Offset(center.x + circleRadius * 0.72f, center.y - circleRadius * 0.72f)
    drawCircle(color = style.fillColor, radius = badgeRadius + (1.5.dp * scale).toPx(), center = badgeCenter)
    drawCircle(color = SUBMITTED_BADGE_GREEN, radius = badgeRadius, center = badgeCenter)
    val check = Path().apply {
        moveTo(badgeCenter.x - badgeRadius * 0.5f, badgeCenter.y + badgeRadius * 0.02f)
        lineTo(badgeCenter.x - badgeRadius * 0.12f, badgeCenter.y + badgeRadius * 0.4f)
        lineTo(badgeCenter.x + badgeRadius * 0.52f, badgeCenter.y - badgeRadius * 0.35f)
    }
    drawPath(
        path = check,
        color = Color.White,
        style = Stroke(width = (1.5.dp * scale).toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private val SUBMITTED_BADGE_GREEN = Color(0xFF2EA043)

@Composable
private fun LollipopHead(
    criterion: CompareCriterion,
    state: LollipopHeadState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    scale: Float = 1f
) {
    val label = stringResource(criterion.labelRes)
    val dimension = lollipopDimension(criterion)
    val density = LocalDensity.current
    val style = lollipopHeadStyle(LollipopHeadVariant.TAB, scale)
    val circleRadius = style.metrics.circleRadius
    val strokeWidth = style.metrics.strokeWidth
    val textSizePx = style.metrics.textSizePx
    val textHeight = with(density) { textSizePx.toDp() }
    val indicatorSpace = 8.dp * scale
    val indicatorSpacePx = with(density) { indicatorSpace.toPx() }
    val indicatorGapPx = with(density) { (3.dp * scale).toPx() }
    val indicatorWidthPx = with(density) { (12.dp * scale).toPx() }
    val indicatorHeightPx = with(density) { (3.dp * scale).toPx() }
    val interactionSource = remember { MutableInteractionSource() }
    Canvas(
        modifier = modifier
            .size(width = 36.dp * scale, height = 34.dp * scale + textHeight + indicatorSpace)
            .selectable(
                selected = state.selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics {
                contentDescription = label
                stateDescription = state.score.toString()
            }
    ) {
        val center = Offset(size.width / 2f, indicatorSpacePx + (size.height - indicatorSpacePx - textSizePx) / 2f)
        drawLollipopHead(
            center = center,
            dimension = dimension,
            state = state,
            style = style
        )
        if (state.selected) {
            drawRoundRect(
                color = dimension.color,
                topLeft = Offset(
                    center.x - indicatorWidthPx / 2f,
                    center.y - circleRadius - strokeWidth / 2f - indicatorGapPx - indicatorHeightPx
                ),
                size = Size(indicatorWidthPx, indicatorHeightPx),
                cornerRadius = CornerRadius(indicatorHeightPx / 2f)
            )
        }
    }
}

@Composable
internal fun LollipopHeadsRow(
    scores: Map<String, Int>,
    mainScore: Int,
    activeIndex: MutableIntState,
    modifier: Modifier = Modifier,
    submittedCriteria: Set<String> = emptySet(),
    touchedCriteria: Set<String>? = null,
    onHeadClick: ((Int) -> Unit)? = null
) {
    val mainCriterion = remember {
        CompareCriterion(
            id = COMPACT_MAIN_CRITERION_ID,
            labelRes = R.string.compare_criteria_largely_recommended,
            iconRes = R.drawable.logo_small
        )
    }
    // Row order: largely_recommended first, then the 10 extra criteria.
    // LollipopDescriptionRow indexes into (EXTRA_CRITERIA + main), so the
    // main head at row position 0 maps to description index EXTRA_CRITERIA.size.
    val rowDimensions = remember(mainCriterion) { listOf(mainCriterion) + EXTRA_CRITERIA }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // Each head is 36.dp wide by design. If the screen can't fit that many
        // heads side-by-side, scale them down so they all fit on one line.
        val count = rowDimensions.size
        val slotWidth = maxWidth / count
        val scale = (slotWidth / 36.dp).coerceAtMost(1f)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            rowDimensions.forEachIndexed { rowIdx, dim ->
                val descIdx = headsRowDescriptionIndex(rowIdx)
                LollipopHead(
                    criterion = dim,
                    state = LollipopHeadState(
                        score = criterionScore(dim.id, mainScore, scores),
                        selected = activeIndex.intValue == descIdx,
                        submitted = dim.id in submittedCriteria,
                        touched = touchedCriteria?.let { dim.id in it } ?: true
                    ),
                    onClick = {
                        if (onHeadClick != null) {
                            onHeadClick(descIdx)
                        } else {
                            activeIndex.intValue = descIdx
                        }
                    },
                    scale = scale
                )
            }
        }
    }
}

internal val LOLLIPOP_COLORS = mapOf(
    "reliability" to Color(0xFF4F77DD),
    "pedagogy" to Color(0xFFC28BED),
    "importance" to Color(0xFFDC8A5D),
    "layman_friendly" to Color(0xFF4BB061),
    "entertaining_relaxing" to Color(0xFFD8B36D),
    "engaging" to Color(0xFFDFC642),
    "diversity_inclusion" to Color(0xFF76C6CB),
    "better_habits" to Color(0xFF9DD654),
    "backfire_risk" to Color(0xFFD37A80),
    "largely_recommended" to Color(0xFFFFCA1D)
)

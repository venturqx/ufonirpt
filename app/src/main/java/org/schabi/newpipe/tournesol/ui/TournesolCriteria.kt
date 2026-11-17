@file:JvmName("TournesolCriteria")

package org.schabi.newpipe.tournesol.ui

import org.schabi.newpipe.R
import org.schabi.newpipe.tournesol.MAIN_CRITERION_ID

internal data class TournesolCriterion(
    val id: String,
    val shortLabelRes: Int,
    val labelRes: Int,
    val descriptionRes: Int,
    val iconRes: Int,
    val color: Int
)

internal val MAIN_CRITERION = TournesolCriterion(
    id = MAIN_CRITERION_ID,
    shortLabelRes = R.string.compare_criteria_largely_recommended,
    labelRes = R.string.compare_criteria_largely_recommended,
    descriptionRes = R.string.compare_criteria_desc_largely_recommended,
    iconRes = R.drawable.logo_small,
    color = 0xFFFFCA1D.toInt()
)

internal val EXTRA_CRITERIA = listOf(
    TournesolCriterion(
        id = "reliability",
        shortLabelRes = R.string.compare_criteria_reliability,
        labelRes = R.string.tournesol_criteria_reliability,
        descriptionRes = R.string.compare_criteria_desc_reliability,
        iconRes = R.drawable.reliability,
        color = 0xFF4F77DD.toInt()
    ),
    TournesolCriterion(
        id = "pedagogy",
        shortLabelRes = R.string.compare_criteria_pedagogy,
        labelRes = R.string.tournesol_criteria_pedagogy,
        descriptionRes = R.string.compare_criteria_desc_pedagogy,
        iconRes = R.drawable.pedagogy,
        color = 0xFFC28BED.toInt()
    ),
    TournesolCriterion(
        id = "importance",
        shortLabelRes = R.string.compare_criteria_importance,
        labelRes = R.string.tournesol_criteria_importance,
        descriptionRes = R.string.compare_criteria_desc_importance,
        iconRes = R.drawable.importance,
        color = 0xFFDC8A5D.toInt()
    ),
    TournesolCriterion(
        id = "layman_friendly",
        shortLabelRes = R.string.compare_criteria_layman_friendly,
        labelRes = R.string.tournesol_criteria_layman_friendly,
        descriptionRes = R.string.compare_criteria_desc_layman_friendly,
        iconRes = R.drawable.layman_friendly,
        color = 0xFF4BB061.toInt()
    ),
    TournesolCriterion(
        id = "entertaining_relaxing",
        shortLabelRes = R.string.compare_criteria_entertaining_relaxing,
        labelRes = R.string.tournesol_criteria_entertaining_relaxing,
        descriptionRes = R.string.compare_criteria_desc_entertaining_relaxing,
        iconRes = R.drawable.entertaining_relaxing,
        color = 0xFFD8B36D.toInt()
    ),
    TournesolCriterion(
        id = "engaging",
        shortLabelRes = R.string.compare_criteria_engaging,
        labelRes = R.string.tournesol_criteria_engaging,
        descriptionRes = R.string.compare_criteria_desc_engaging,
        iconRes = R.drawable.engaging,
        color = 0xFFDFC642.toInt()
    ),
    TournesolCriterion(
        id = "diversity_inclusion",
        shortLabelRes = R.string.compare_criteria_diversity_inclusion,
        labelRes = R.string.tournesol_criteria_diversity_inclusion,
        descriptionRes = R.string.compare_criteria_desc_diversity_inclusion,
        iconRes = R.drawable.diversity_inclusion,
        color = 0xFF76C6CB.toInt()
    ),
    TournesolCriterion(
        id = "better_habits",
        shortLabelRes = R.string.compare_criteria_better_habits,
        labelRes = R.string.tournesol_criteria_better_habits,
        descriptionRes = R.string.compare_criteria_desc_better_habits,
        iconRes = R.drawable.better_habits,
        color = 0xFF9DD654.toInt()
    ),
    TournesolCriterion(
        id = "backfire_risk",
        shortLabelRes = R.string.compare_criteria_backfire_risk,
        labelRes = R.string.tournesol_criteria_backfire_risk,
        descriptionRes = R.string.compare_criteria_desc_backfire_risk,
        iconRes = R.drawable.backfire_risk,
        color = 0xFFD37A80.toInt()
    )
)

private val EXTRA_CRITERIA_BY_ID = EXTRA_CRITERIA.associateBy { it.id }
private val EXTRA_CRITERIA_ORDER = EXTRA_CRITERIA.mapIndexed { index, criterion -> criterion.id to index }.toMap()

internal fun findExtraCriterion(id: String): TournesolCriterion? = EXTRA_CRITERIA_BY_ID[id]

internal fun <T> sortedByCatalogOrder(items: List<T>, idOf: (T) -> String): List<T> = items.sortedBy { EXTRA_CRITERIA_ORDER[idOf(it)] ?: Int.MAX_VALUE }

internal fun defaultExtraScores(): Map<String, Int> {
    return EXTRA_CRITERIA.associate { it.id to 0 }
}

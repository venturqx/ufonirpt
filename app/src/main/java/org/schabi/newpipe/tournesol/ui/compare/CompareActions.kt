package org.schabi.newpipe.tournesol.ui.compare

import org.schabi.newpipe.database.history.model.StreamHistoryEntry
import org.schabi.newpipe.tournesol.ComparePairSelection
import org.schabi.newpipe.tournesol.CriteriaScore

internal class CompareActions(
    val onScoreChange: (Int) -> Unit,
    val onExtraScoreChange: (String, Int) -> Unit,
    val onSubmitCriterion: (String, Int, () -> Unit) -> Unit,
    val onSubmitExtrasBatch: (List<CriteriaScore>, () -> Unit) -> Unit,
    val onPairSelectionChange: (ComparePairSelection?) -> Unit,
    val onDismissRecommendations: () -> Unit,
    val onDismissLogin: () -> Unit,
    val onShowLogin: () -> Unit,
    val onRegister: () -> Unit,
    val onLogin: (String, String) -> Unit,
    val onNavigateToVideo: ((Int, String, String) -> Unit)? = null,
    val onRandomizeLeft: () -> Unit = {},
    val onRandomizeRight: () -> Unit = {},
    val onDropSuggestion: (SuggestionSlot) -> Unit = {},
    val onPin: (StreamHistoryEntry) -> Unit = {},
    val onSetNote: (StreamHistoryEntry, String) -> Unit = { _, _ -> },
    val onDeleteBookmark: (StreamHistoryEntry) -> Unit = {},
    val isPairCompared: (ComparePairSelection) -> Boolean = { false },
    val comparisonCountOf: (StreamHistoryEntry) -> Int = { 0 },
    val onRetryPair: () -> Unit = {},
    val onRetryRecommendations: () -> Unit = {}
)

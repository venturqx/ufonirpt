package org.schabi.newpipe.tournesol.ui.compare

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.rememberNestedScrollInteropConnection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.schabi.newpipe.R
import org.schabi.newpipe.database.history.model.StreamHistoryEntry
import org.schabi.newpipe.tournesol.COMPACT_MAIN_CRITERION_ID
import org.schabi.newpipe.tournesol.ComparePairSelection
import org.schabi.newpipe.tournesol.CompareRepository
import org.schabi.newpipe.tournesol.CriteriaScore
import org.schabi.newpipe.tournesol.ui.login.TournesolLoginDialog
import org.schabi.newpipe.tournesol.ui.lollipop.LollipopPickerWithIntro

private val COMPACT_DIMENSIONS = listOf(
    CompareCriterion(
        id = COMPACT_MAIN_CRITERION_ID,
        labelRes = R.string.compare_criteria_largely_recommended,
        iconRes = R.drawable.logo_small
    )
) + EXTRA_CRITERIA

@Composable
private fun WithScores(
    state: CompareUiState,
    content: @Composable (scores: Map<String, Int>, mainScore: Int) -> Unit
) {
    content(state.extraScores, state.score)
}

@Composable
internal fun CompareCompactScreen(
    state: CompareUiState,
    onScoreChange: (Int) -> Unit,
    onExtraScoreChange: (String, Int) -> Unit,
    onSubmitCriterion: (String, Int, () -> Unit) -> Unit,
    onSubmitExtrasBatch: (List<CriteriaScore>, () -> Unit) -> Unit,
    onPairSelectionChange: (ComparePairSelection?) -> Unit,
    onDismissRecommendations: () -> Unit,
    onDismissLogin: () -> Unit,
    onShowLogin: () -> Unit,
    onRegister: () -> Unit,
    onLogin: (String, String) -> Unit,
    onNavigateToVideo: ((Int, String, String) -> Unit)? = null,
    onRandomizeLeft: () -> Unit = {},
    onRandomizeRight: () -> Unit = {},
    onDropSuggestion: (SuggestionSlot) -> Unit = {},
    onPin: (StreamHistoryEntry) -> Unit = {},
    onSetNote: (StreamHistoryEntry, String) -> Unit = { _, _ -> },
    onDeleteBookmark: (StreamHistoryEntry) -> Unit = {},
    isPairCompared: (ComparePairSelection) -> Boolean = { false },
    comparisonCountOf: (StreamHistoryEntry) -> Int = { 0 },
    onRetryPair: () -> Unit = {},
    onRetryRecommendations: () -> Unit = {},
    showGreeting: Boolean = true,
    reserveMiniPlayerSpace: Boolean = true,
    externalScroll: Boolean = false,
    onContentMeasured: ((Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val embedInDetail = !reserveMiniPlayerSpace
    val pickerDragScore = remember { mutableStateOf<Int?>(null) }
    val isDraggingLeft = remember { derivedStateOf { (pickerDragScore.value ?: 0) < 0 } }
    val isDraggingRight = remember { derivedStateOf { (pickerDragScore.value ?: 0) > 0 } }
    val overlay = rememberCompareCompactOverlayState(context)
    val leftEntries = remember(state.historyEntries, state.currentEntry) {
        compactLeftEntries(state.historyEntries, state.currentEntry)
    }
    val rightEntries = state.historyEntries
    val selection = rememberCompareCompactSelectionState()
    selection.followEntries(leftEntries, rightEntries)
    val pair = compareCompactPair(
        leftEntries,
        rightEntries,
        selection.leftHistoryIndex,
        selection.rightHistoryIndex,
        state.suggestedLeft,
        state.suggestedRight,
        state.currentEntry
    )
    selection.anchorTo(pair)
    val overlayEntries = remember(overlay.target, leftEntries, rightEntries, pair.right.avoid, state.currentEntry) {
        compactOverlayEntries(overlay.target, leftEntries, rightEntries, pair.right.avoid, state.currentEntry)
    }
    val overlayChoices = CompareCompactOverlayChoices(
        entries = overlayEntries,
        avoid = pair.side(overlay.target).avoid,
        against = pair.side(overlay.target).stepAvoid
    )
    val playingPulse = if (pair.left.isCurrent || pair.right.isCurrent) {
        rememberPlayingPulse()
    } else {
        null
    }
    val screenStatus = compareScreenStatus(state, pair.selection, CompareRepository::buildTournesolUid)
    CompareCompactEffects(
        state = state,
        pair = pair,
        selection = selection,
        overlay = overlay,
        overlayEntryCount = overlayEntries.size,
        onScoreChange = onScoreChange,
        onExtraScoreChange = onExtraScoreChange,
        onPairSelectionChange = onPairSelectionChange
    )
    LaunchedEffect(screenStatus) {
        if (screenStatus != CompareScreenStatus.Ready) {
            pickerDragScore.value = null
        }
    }

    CompareCompactScaffold(
        reserveMiniPlayerSpace = reserveMiniPlayerSpace,
        externalScroll = externalScroll,
        onContentMeasured = onContentMeasured,
        overlay = {
            CompareCompactHistoryOverlay(
                state = state,
                pair = pair,
                selection = selection,
                overlay = overlay,
                choices = overlayChoices,
                context = context,
                onDropSuggestion = onDropSuggestion,
                onNavigateToVideo = onNavigateToVideo,
                onPin = onPin,
                onDeleteBookmark = onDeleteBookmark,
                isPairCompared = isPairCompared,
                comparisonCountOf = comparisonCountOf
            )
        }
    ) { wideLayout ->
        CompareCompactSections(
            wideLayout = wideLayout,
            greetingSection = {
                if (showGreeting || screenStatus == CompareScreenStatus.NeedsLogin) {
                    UserGreetingBanner(
                        username = state.username,
                        comparisonCount = state.comparisonCount,
                        weeklyComparisons = state.weeklyComparisons,
                        dailyComparisons = state.dailyComparisons,
                        onLogin = onShowLogin,
                        onRegister = onRegister
                    )
                }
            },
            pairSection = {
                CompareCompactPairSection(
                    pair = pair,
                    selection = selection,
                    overlay = overlay,
                    isDraggingLeft = isDraggingLeft,
                    isDraggingRight = isDraggingRight,
                    playingPulse = playingPulse,
                    onNavigateToVideo = onNavigateToVideo,
                    onRandomizeLeft = onRandomizeLeft,
                    onRandomizeRight = onRandomizeRight,
                    onDropSuggestion = onDropSuggestion
                )
            },
            ratingSection = {
                CompareCompactRatingSection(
                    state = state,
                    screenStatus = screenStatus,
                    pairKey = pair.selection,
                    pickerDragScore = pickerDragScore,
                    showDescription = !embedInDetail,
                    onRetryPair = onRetryPair,
                    onScoreChange = onScoreChange,
                    onExtraScoreChange = onExtraScoreChange,
                    onSubmitCriterion = onSubmitCriterion,
                    onSubmitExtrasBatch = onSubmitExtrasBatch
                )
            }
        )
        CompareCompactNotes(state = state, pair = pair)
    }

    CompareCompactDialogs(
        state = state,
        overlay = overlay,
        onSetNote = onSetNote,
        onRetryRecommendations = onRetryRecommendations,
        onDismissRecommendations = onDismissRecommendations,
        onDismissLogin = onDismissLogin,
        onRegister = onRegister,
        onLogin = onLogin
    )
}

@Composable
private fun CompareCompactEffects(
    state: CompareUiState,
    pair: CompareCompactPair,
    selection: CompareCompactSelectionState,
    overlay: CompareCompactOverlayState,
    overlayEntryCount: Int,
    onScoreChange: (Int) -> Unit,
    onExtraScoreChange: (String, Int) -> Unit,
    onPairSelectionChange: (ComparePairSelection?) -> Unit
) {
    val leftEntries = pair.left.entries
    val rightEntries = pair.right.entries
    val selectedHistoryEntryLeft = pair.left.selected
    val selectedHistoryEntryRight = pair.right.selected
    val hasSuggestedLeft = pair.left.hasSuggested
    val hasSuggestedRight = pair.right.hasSuggested
    val currentPairSelection = pair.selection
    val overlayPageSize = overlay.pageSize
    val leftStreamId = selectedHistoryEntryLeft?.streamId
    val rightStreamId = selectedHistoryEntryRight?.streamId
    var lastLeftStreamId by remember { mutableStateOf(leftStreamId) }
    var lastRightStreamId by remember { mutableStateOf(rightStreamId) }
    LaunchedEffect(leftEntries, rightEntries) {
        if (leftEntries.isEmpty() && rightEntries.isEmpty()) {
            overlay.resetPosition()
        }
        selection.settle(
            leftEntries,
            rightEntries,
            seedAllowed = state.currentEntry == null &&
                !hasSuggestedLeft && !hasSuggestedRight
        )
    }
    LaunchedEffect(selectedHistoryEntryLeft, selectedHistoryEntryRight, hasSuggestedLeft, hasSuggestedRight) {
        selection.keepSidesDistinct(pair)
    }
    BackHandler(enabled = overlay.show) {
        overlay.show = false
    }
    LaunchedEffect(overlay.show) {
        overlay.onShowChanged()
    }
    LaunchedEffect(leftStreamId, rightStreamId) {
        val hasChanged =
            leftStreamId != lastLeftStreamId || rightStreamId != lastRightStreamId
        if (hasChanged) {
            lastLeftStreamId = leftStreamId
            lastRightStreamId = rightStreamId
            onScoreChange(0)
            COMPACT_DIMENSIONS.forEach { criterion ->
                if (criterion.id != COMPACT_MAIN_CRITERION_ID) {
                    onExtraScoreChange(criterion.id, 0)
                }
            }
        }
    }
    LaunchedEffect(overlay.show, overlay.target, overlayEntryCount, overlayPageSize) {
        overlay.keepInRange(overlayEntryCount, overlayPageSize)
    }
    LaunchedEffect(currentPairSelection) {
        onPairSelectionChange(currentPairSelection)
    }
}

@Composable
private fun CompareCompactScaffold(
    reserveMiniPlayerSpace: Boolean,
    externalScroll: Boolean,
    onContentMeasured: ((Int) -> Unit)?,
    overlay: @Composable () -> Unit,
    content: @Composable ColumnScope.(wideLayout: Boolean) -> Unit
) {
    val density = LocalDensity.current
    val miniPlayerHeight = dimensionResource(R.dimen.mini_player_height)
    val bottomContentPadding = if (reserveMiniPlayerSpace) miniPlayerHeight + 12.dp else 0.dp
    val embedInDetail = !reserveMiniPlayerSpace
    val compactNestedScrollInterop = rememberNestedScrollInteropConnection()
    BoxWithConstraints(
        modifier = Modifier
            .then(if (externalScroll) Modifier.fillMaxWidth().wrapContentHeight() else Modifier.fillMaxSize())
            .then(
                if (reserveMiniPlayerSpace) Modifier.navigationBarsPadding() else Modifier
            )
    ) {
        val scale = computeCompareScale(maxWidth.value)
        val windowHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
        val wideLayout = isCompareWideLayout(maxWidth.value, windowHeight.value)
        CompositionLocalProvider(LocalCompareScale provides scale) {
            Box(
                modifier = Modifier
                    .then(if (embedInDetail || externalScroll) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                    .padding(
                        start = 16.dp * scale,
                        end = 16.dp * scale,
                        top = 12.dp * scale
                    )
            ) {
                Column(
                    modifier = Modifier
                        .then(if (embedInDetail || externalScroll) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                        .zIndex(1f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (externalScroll) {
                                    Modifier
                                        .nestedScroll(compactNestedScrollInterop)
                                        .onGloballyPositioned { coords ->
                                            onContentMeasured?.invoke(coords.size.height)
                                        }
                                } else if (embedInDetail) {
                                    Modifier
                                        .nestedScroll(compactNestedScrollInterop)
                                        .verticalScroll(rememberScrollState())
                                        .onGloballyPositioned { coords ->
                                            onContentMeasured?.invoke(coords.size.height)
                                        }
                                } else {
                                    Modifier
                                        .weight(1f, fill = false)
                                        .nestedScroll(compactNestedScrollInterop)
                                        .verticalScroll(rememberScrollState())
                                }
                            )
                            .padding(bottom = bottomContentPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        content(wideLayout)
                    }
                }

                overlay()
            }
        }
    }
}

@Composable
private fun CompareCompactSections(
    wideLayout: Boolean,
    greetingSection: @Composable () -> Unit,
    pairSection: @Composable () -> Unit,
    ratingSection: @Composable () -> Unit
) {
    val scale = LocalCompareScale.current
    if (wideLayout) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp * scale)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pairSection()
                greetingSection()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ratingSection()
            }
        }
    } else {
        greetingSection()
        pairSection()
        ratingSection()
    }
}

@Composable
private fun CompareCompactRatingSection(
    state: CompareUiState,
    screenStatus: CompareScreenStatus,
    pairKey: ComparePairSelection?,
    pickerDragScore: MutableState<Int?>,
    showDescription: Boolean,
    onRetryPair: () -> Unit,
    onScoreChange: (Int) -> Unit,
    onExtraScoreChange: (String, Int) -> Unit,
    onSubmitCriterion: (String, Int, () -> Unit) -> Unit,
    onSubmitExtrasBatch: (List<CriteriaScore>, () -> Unit) -> Unit
) {
    if (screenStatus != CompareScreenStatus.Ready) {
        CompareStatusPanel(status = screenStatus, onRetry = onRetryPair)
        return
    }

    val scale = LocalCompareScale.current
    val horizontalPadding = 16.dp * scale
    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val extraPx = (horizontalPadding * 2)
                    .roundToPx()
                val expandedWidth = constraints.maxWidth + extraPx
                val placeable = measurable.measure(
                    constraints.copy(
                        minWidth = expandedWidth,
                        maxWidth = expandedWidth
                    )
                )
                layout(constraints.maxWidth, placeable.height) {
                    placeable.place(-horizontalPadding.roundToPx(), 0)
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(R.color.tournesol_surface_band))
        ) {
            WithScores(state) { scores, mainScore ->
                LollipopPickerWithIntro(
                    pairKey = pairKey,
                    scores = scores,
                    onScoreChange = onExtraScoreChange,
                    mainScore = mainScore,
                    onMainScoreChange = onScoreChange,
                    mainSubmitted = state.submitted,
                    submitInProgress = state.submitInProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding),
                    hoistedDragScore = pickerDragScore,
                    progress = state.picker,
                    showDescription = showDescription,
                    onSubmit1Request = onSubmitCriterion,
                    onSubmitExtrasBatch = onSubmitExtrasBatch
                )
            }
        }
    }
}

@Composable
private fun CompareCompactDialogs(
    state: CompareUiState,
    overlay: CompareCompactOverlayState,
    onSetNote: (StreamHistoryEntry, String) -> Unit,
    onRetryRecommendations: () -> Unit,
    onDismissRecommendations: () -> Unit,
    onDismissLogin: () -> Unit,
    onRegister: () -> Unit,
    onLogin: (String, String) -> Unit
) {
    overlay.noteDialogEntry?.let { entry ->
        RateLaterNoteDialog(
            entry = entry,
            initialNote = state.noteOf(entry),
            accentColor = compactAccent(overlay.target),
            onDismiss = { overlay.noteDialogEntry = null },
            onConfirm = { note ->
                onSetNote(entry, note)
                overlay.noteDialogEntry = null
            }
        )
    }

    if (state.showRecommendationsDialog) {
        val comparisons = state.recommendations
        CompareComparisonsFullScreen(
            recommendations = (comparisons as? CompareRecommendations.Loaded)?.items.orEmpty(),
            totalCount = comparisons.totalCount,
            isLoading = comparisons == CompareRecommendations.Loading,
            errorMessage = (comparisons as? CompareRecommendations.Failed)?.message?.resolve(),
            onRetry = onRetryRecommendations,
            onDismiss = onDismissRecommendations
        )
    }

    val login = state.login
    if (login != CompareLoginState.Hidden) {
        TournesolLoginDialog(
            inProgress = login == CompareLoginState.Submitting,
            errorMessage = (login as? CompareLoginState.Open)?.error?.resolve(),
            onDismiss = onDismissLogin,
            onRegister = onRegister,
            onLogin = onLogin
        )
    }
}

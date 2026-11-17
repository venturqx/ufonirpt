package org.schabi.newpipe.tournesol.ui.scores;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import org.schabi.newpipe.R;
import org.schabi.newpipe.tournesol.CriterionDistribution;
import org.schabi.newpipe.tournesol.CriterionScore;
import org.schabi.newpipe.tournesol.TournesolEntityApi;
import org.schabi.newpipe.tournesol.TournesolEntityParser;
import org.schabi.newpipe.tournesol.TournesolHelper;
import org.schabi.newpipe.tournesol.TournesolRating;
import org.schabi.newpipe.tournesol.TournesolScoreCache;
import org.schabi.newpipe.tournesol.ui.TournesolCriteria;
import org.schabi.newpipe.tournesol.ui.TournesolVideoRef;
import org.schabi.newpipe.tournesol.ui.lollipop.LollipopChartViewKt;
import org.schabi.newpipe.views.ScoreCacheUrls;
import org.schabi.newpipe.views.ScoreCardLoad;
import org.schabi.newpipe.views.SkeletonPillDrawable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.disposables.CompositeDisposable;

public class TournesolScoreCard extends LinearLayout {

    public interface RatingListener {
        void onRatingLoaded(boolean hasInsufficientReason, long score);
    }

    private final Map<String, CriterionDistribution> criteriaDistributions = new LinkedHashMap<>();
    private final TournesolCriteriaChart criteriaChart =
            new TournesolCriteriaChart(getContext(), criteriaDistributions);
    private final CompositeDisposable disposables = new CompositeDisposable();
    private final ScoreCardLoad load = new ScoreCardLoad();

    private LinearLayout tournesolInfoSection;
    private LinearLayout tournesolCriteriaSection;
    private TextView tournesolScoreValue;
    private ImageView tournesolLogo;
    private TextView tournesolUnsafeEmoji;
    private LinearLayout tournesolDistributionContainer;
    private TextView tournesolContributors;
    private TextView tournesolComparisons;
    private FrameLayout tournesolLollipopContainer;
    private LinearLayout tournesolStatusRow;
    private LinearLayout tournesolScoreRow;
    private LinearLayout tournesolScoreSkeleton;
    private View tournesolCriteriaSkeleton;
    private LinearLayout tournesolCriteriaEmpty;
    private TextView tournesolStatusText;
    private TextView tournesolStatusRetry;

    @Nullable
    private TournesolVideoRef video;
    @Nullable
    private RatingListener ratingListener;
    @Nullable
    private Runnable compareListener;
    private ValueAnimator skeletonPulse;

    public TournesolScoreCard(final Context context) {
        super(context);
        init();
    }

    public TournesolScoreCard(final Context context, @Nullable final AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public TournesolScoreCard(final Context context, @Nullable final AttributeSet attrs,
                              final int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setOrientation(VERTICAL);
        LayoutInflater.from(getContext()).inflate(R.layout.view_tournesol_score_card, this, true);

        tournesolInfoSection = findViewById(R.id.tournesol_info_section);
        tournesolCriteriaSection = findViewById(R.id.tournesol_criteria_section);
        tournesolScoreValue = findViewById(R.id.tournesol_score_value);
        tournesolLogo = findViewById(R.id.tournesol_logo);
        tournesolUnsafeEmoji = findViewById(R.id.tournesol_unsafe_emoji);
        tournesolDistributionContainer = findViewById(R.id.tournesol_distribution_container);
        tournesolContributors = findViewById(R.id.tournesol_contributors);
        tournesolComparisons = findViewById(R.id.tournesol_comparisons);
        tournesolLollipopContainer = findViewById(R.id.tournesol_lollipop_container);
        tournesolStatusRow = findViewById(R.id.tournesol_status_row);
        tournesolScoreRow = findViewById(R.id.tournesol_score_row);
        tournesolScoreSkeleton = findViewById(R.id.tournesol_score_skeleton);
        tournesolCriteriaSkeleton = findViewById(R.id.tournesol_criteria_skeleton);
        tournesolCriteriaEmpty = findViewById(R.id.tournesol_criteria_empty);
        findViewById(R.id.tournesol_compare_it).setOnClickListener(v -> {
            if (compareListener != null) {
                compareListener.run();
            }
        });
        initSkeleton();
        tournesolStatusText = findViewById(R.id.tournesol_status_text);
        tournesolStatusRetry = findViewById(R.id.tournesol_status_retry);
        tournesolStatusRetry.setOnClickListener(v -> retry());
    }

    private void retry() {
        if (video != null && ratingListener != null) {
            bind(video, ratingListener);
        }
    }

    public void setOnCompareClickListener(@Nullable final Runnable listener) {
        this.compareListener = listener;
    }

    private void showNotRated() {
        hideSkeleton();
        tournesolScoreValue.setText("—");
        tournesolContributors.setText(R.string.tournesol_detail_no_comparisons);
        tournesolComparisons.setVisibility(GONE);
        tournesolStatusRow.setVisibility(GONE);
        tournesolInfoSection.setVisibility(VISIBLE);
        tournesolCriteriaEmpty.setVisibility(VISIBLE);
        tournesolCriteriaSection.setVisibility(VISIBLE);
    }

    private void showStatus(@StringRes final int messageRes, final boolean retryable) {
        hideSkeleton();
        tournesolStatusText.setText(messageRes);
        tournesolStatusRetry.setVisibility(retryable ? VISIBLE : GONE);
        tournesolStatusRow.setVisibility(VISIBLE);
    }

    private void initSkeleton() {
        final int color = ContextCompat.getColor(getContext(), R.color.tournesol_skeleton);
        findViewById(R.id.tournesol_skeleton_score)
                .setBackground(new SkeletonPillDrawable(color, 0.6f));
        findViewById(R.id.tournesol_skeleton_contributors)
                .setBackground(new SkeletonPillDrawable(color, 0.5f));
        findViewById(R.id.tournesol_skeleton_comparisons)
                .setBackground(new SkeletonPillDrawable(color, 0.5f));

        final GradientDrawable block = new GradientDrawable();
        block.setColor(color);
        block.setCornerRadius(dpToPx(12));
        tournesolCriteriaSkeleton.setBackground(block);

        skeletonPulse = ValueAnimator.ofFloat(0.4f, 1f);
        skeletonPulse.setDuration(800);
        skeletonPulse.setRepeatMode(ValueAnimator.REVERSE);
        skeletonPulse.setRepeatCount(ValueAnimator.INFINITE);
        skeletonPulse.addUpdateListener(animator -> {
            final float alpha = (float) animator.getAnimatedValue();
            tournesolScoreSkeleton.setAlpha(alpha);
            tournesolCriteriaSkeleton.setAlpha(alpha);
        });
    }

    private void showSkeleton() {
        tournesolStatusRow.setVisibility(GONE);
        tournesolScoreRow.setVisibility(GONE);
        tournesolScoreSkeleton.setVisibility(VISIBLE);
        tournesolInfoSection.setVisibility(VISIBLE);
        tournesolCriteriaSkeleton.setVisibility(VISIBLE);
        tournesolCriteriaSection.setVisibility(VISIBLE);
        skeletonPulse.start();
    }

    private void hideSkeleton() {
        skeletonPulse.cancel();
        tournesolScoreSkeleton.setVisibility(GONE);
        tournesolScoreRow.setVisibility(VISIBLE);
        tournesolCriteriaSkeleton.setVisibility(GONE);
        tournesolInfoSection.setVisibility(GONE);
        tournesolCriteriaSection.setVisibility(GONE);
    }

    public void bind(@NonNull final TournesolVideoRef videoRef,
                     @NonNull final RatingListener listener) {
        this.video = videoRef;
        this.ratingListener = listener;

        tournesolInfoSection.setVisibility(GONE);
        tournesolCriteriaSection.setVisibility(GONE);
        tournesolCriteriaEmpty.setVisibility(GONE);
        tournesolComparisons.setVisibility(VISIBLE);
        tournesolLollipopContainer.removeAllViews();
        tournesolLollipopContainer.setVisibility(GONE);
        tournesolDistributionContainer.removeAllViews();
        tournesolDistributionContainer.setVisibility(GONE);
        tournesolLogo.setVisibility(VISIBLE);
        tournesolUnsafeEmoji.setVisibility(GONE);
        criteriaDistributions.clear();

        disposables.clear();
        startFetches(load.onBind());
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startFetches(load.onAttached());
    }

    @Override
    protected void onDetachedFromWindow() {
        disposables.clear();
        skeletonPulse.cancel();
        load.onDetached();
        super.onDetachedFromWindow();
    }

    private void startFetches(final Set<ScoreCardLoad.Fetch> fetches) {
        if (fetches.contains(ScoreCardLoad.Fetch.INFO)) {
            fetchTournesolInfo();
        }
        if (fetches.contains(ScoreCardLoad.Fetch.DISTRIBUTION)) {
            fetchTournesolDistribution();
        }
    }

    private void fetchTournesolInfo() {
        if (video == null) {
            return;
        }
        final TournesolRating cached =
                TournesolEntityApi.cachedRating(video.getServiceId(), video.getVideoId());
        if (cached != null) {
            load.onFinished(ScoreCardLoad.Fetch.INFO);
            displayTournesolInfo(cached);
            return;
        }
        showSkeleton();
        disposables.add(
                TournesolEntityApi.fetchRating(video.getServiceId(), video.getVideoId())
                .observeOn(AndroidSchedulers.mainThread())
                .doOnTerminate(() -> load.onFinished(ScoreCardLoad.Fetch.INFO))
                .subscribe(
                        this::displayTournesolInfo,
                        throwable -> showStatus(R.string.tournesol_detail_load_error, true),
                        this::showNotRated
                )
        );
    }

    private void displayTournesolInfo(final TournesolRating rating) {
        if (video == null) {
            return;
        }
        hideSkeleton();
        final double tournesolScore = rating.getScore();
        final List<String> unsafeReasons = rating.getUnsafeReasons();

        final long roundedScore = Math.round(tournesolScore);
        cacheScore(video, roundedScore, unsafeReasons);

        final int nComparisons = rating.getComparisonCount();
        final int nContributors = rating.getContributorCount();

        tournesolScoreValue.setText(LollipopChartViewKt.formatScore(tournesolScore, 1));
        tournesolContributors.setText(getResources().getQuantityString(
                R.plurals.tournesol_detail_contributors, nContributors, nContributors));
        tournesolComparisons.setText(
                getContext().getString(R.string.tournesol_detail_comparisons, nComparisons));

        final boolean isInsufficient = TournesolHelper.hasInsufficientReason(unsafeReasons);
        if (isInsufficient) {
            tournesolLogo.setVisibility(GONE);
            tournesolUnsafeEmoji.setVisibility(VISIBLE);
        }

        if (ratingListener != null) {
            ratingListener.onRatingLoaded(isInsufficient, roundedScore);
        }

        displayCriteriaScores(rating.getCriterionScores());

        tournesolStatusRow.setVisibility(GONE);
        tournesolInfoSection.setVisibility(VISIBLE);
    }

    private static void cacheScore(final TournesolVideoRef videoRef, final long roundedScore,
                                   final List<String> unsafeReasons) {
        for (final String url : ScoreCacheUrls.of(videoRef.getOriginalUrl(), videoRef.getUrl())) {
            TournesolScoreCache.INSTANCE.put(url, roundedScore, unsafeReasons);
        }
    }

    private void displayCriteriaScores(final List<CriterionScore> criteriaScores) {
        final List<CriterionScore> sortedEntries = TournesolCriteria.sortedByCatalogOrder(
                criteriaScores, CriterionScore::getCriteria);

        if (!sortedEntries.isEmpty()) {
            createLollipopChart(sortedEntries);
        }
    }

    private void createLollipopChart(final List<CriterionScore> entries) {
        tournesolLollipopContainer.removeAllViews();
        tournesolLollipopContainer.addView(criteriaChart.create(entries));
        tournesolLollipopContainer.setVisibility(VISIBLE);
        tournesolCriteriaSection.setVisibility(VISIBLE);
    }

    private void fetchTournesolDistribution() {
        if (video == null) {
            return;
        }
        final Map<String, CriterionDistribution> cached =
                TournesolEntityApi.cachedDistributions(video.getServiceId(), video.getVideoId());
        if (cached != null) {
            load.onFinished(ScoreCardLoad.Fetch.DISTRIBUTION);
            displayDistribution(cached);
            return;
        }
        disposables.add(
                TournesolEntityApi.fetchDistributions(video.getServiceId(), video.getVideoId())
                .observeOn(AndroidSchedulers.mainThread())
                .doOnTerminate(() -> load.onFinished(ScoreCardLoad.Fetch.DISTRIBUTION))
                .subscribe(
                        this::displayDistribution,
                        throwable -> { /* silently ignore */ }
                )
        );
    }

    private void displayDistribution(final Map<String, CriterionDistribution> distributions) {
        criteriaDistributions.clear();
        criteriaDistributions.putAll(distributions);

        final CriterionDistribution lr =
                criteriaDistributions.get(TournesolEntityParser.LARGELY_RECOMMENDED);
        if (lr == null) {
            return;
        }
        tournesolDistributionContainer.removeAllViews();
        tournesolDistributionContainer.addView(
                criteriaChart.createDistributionChart(lr.getBins(), lr.getDistribution()));
        tournesolDistributionContainer.setVisibility(VISIBLE);
    }

    private int dpToPx(final float dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp,
                getResources().getDisplayMetrics());
    }
}

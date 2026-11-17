package org.schabi.newpipe.tournesol.ui.scores;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import org.schabi.newpipe.R;
import org.schabi.newpipe.tournesol.CriterionDistribution;
import org.schabi.newpipe.tournesol.CriterionScore;
import org.schabi.newpipe.tournesol.ui.TournesolCriteria;
import org.schabi.newpipe.tournesol.ui.TournesolCriterion;
import org.schabi.newpipe.tournesol.ui.lollipop.LollipopChartView;
import org.schabi.newpipe.views.DistributionCurve;
import org.schabi.newpipe.views.DistributionCurveView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class TournesolCriteriaChart {

    private static final class DescriptionRow {
        private final LinearLayout root;
        private final TextView title;
        private final TextView text;
        private final LinearLayout miniChart;

        DescriptionRow(final LinearLayout root, final TextView title, final TextView text,
                       final LinearLayout miniChart) {
            this.root = root;
            this.title = title;
            this.text = text;
            this.miniChart = miniChart;
        }
    }

    private static final int CHART_HEIGHT_DP = 28;

    private final Context context;
    private final Map<String, CriterionDistribution> criteriaDistributions;

    TournesolCriteriaChart(final Context context,
                           final Map<String, CriterionDistribution> criteriaDistributions) {
        this.context = context;
        this.criteriaDistributions = criteriaDistributions;
    }

    View create(final List<CriterionScore> entries) {
        final LinearLayout wrapper = createChartWrapper();
        final LollipopChartView lollipopView = createLollipopView(entries);
        final DescriptionRow descRow = createDescriptionRow();

        wrapper.addView(lollipopView);
        wrapper.addView(descRow.root);

        lollipopView.setOnSelectionChangedListener(
                index -> onCriterionSelected(entries, index, descRow));
        return wrapper;
    }

    private List<Drawable> loadRadarIcons(final List<CriterionScore> entries) {
        final List<Drawable> icons = new ArrayList<>();
        final int iconSizePx = dpToPx(32);
        for (final CriterionScore entry : entries) {
            final TournesolCriterion style =
                    TournesolCriteria.findExtraCriterion(entry.getCriteria());
            if (style != null) {
                final Drawable d = ContextCompat.getDrawable(context, style.getIconRes());
                if (d != null) {
                    d.setBounds(0, 0, iconSizePx, iconSizePx);
                }
                icons.add(d);
            } else {
                icons.add(null);
            }
        }
        return icons;
    }

    private int[] criterionColors(final List<CriterionScore> entries) {
        final int shade = ContextCompat.getColor(context, R.color.tournesol_accent_shade);
        final int[] colors = new int[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            final TournesolCriterion style =
                    TournesolCriteria.findExtraCriterion(entries.get(i).getCriteria());
            colors[i] = ColorUtils.compositeColors(
                    shade, style != null ? style.getColor() : Color.WHITE);
        }
        return colors;
    }

    private LinearLayout createChartWrapper() {
        final LinearLayout wrapper = new LinearLayout(context);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.CENTER_HORIZONTAL);
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);
        return wrapper;
    }

    private LollipopChartView createLollipopView(final List<CriterionScore> entries) {
        final List<Drawable> icons = loadRadarIcons(entries);
        final int[] colors = criterionColors(entries);
        final LollipopChartView lollipopView = new LollipopChartView(
                context, entries, icons, colors, dpToPx(18));

        final int glowPadding = dpToPx(8);
        final LinearLayout.LayoutParams chartParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lollipopView.setLayoutParams(chartParams);
        lollipopView.setPadding(glowPadding, glowPadding, glowPadding, glowPadding);
        return lollipopView;
    }

    private DescriptionRow createDescriptionRow() {
        final LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        final LinearLayout.LayoutParams rootParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rootParams.topMargin = dpToPx(12);
        root.setLayoutParams(rootParams);
        root.setVisibility(View.GONE);

        final LinearLayout titleRow = new LinearLayout(context);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        final TextView title = createDescriptionTitle();
        final LinearLayout miniChart = createMiniChartContainer();
        final TextView text = createDescriptionText();

        titleRow.addView(title);
        titleRow.addView(miniChart);
        root.addView(titleRow);
        root.addView(text);
        return new DescriptionRow(root, title, text, miniChart);
    }

    private TextView createDescriptionTitle() {
        final TextView title = new TextView(context);
        title.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(ContextCompat.getColor(context, R.color.tournesol_content));
        title.setMaxLines(1);
        return title;
    }

    private TextView createDescriptionText() {
        final TextView text = new TextView(context);
        final LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        textParams.topMargin = dpToPx(4);
        text.setLayoutParams(textParams);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        text.setLineSpacing(dpToPx(2), 1f);
        text.setTextColor(ContextCompat.getColor(context, R.color.tournesol_content_muted));
        return text;
    }

    private LinearLayout createMiniChartContainer() {
        final LinearLayout miniChart = new LinearLayout(context);
        final LinearLayout.LayoutParams miniParams = new LinearLayout.LayoutParams(
                dpToPx(64), LinearLayout.LayoutParams.WRAP_CONTENT);
        miniParams.setMarginStart(dpToPx(16));
        miniChart.setLayoutParams(miniParams);
        return miniChart;
    }

    private void onCriterionSelected(final List<CriterionScore> entries,
                                     @Nullable final Integer index,
                                     final DescriptionRow descRow) {
        if (index == null) {
            descRow.root.setVisibility(View.GONE);
            return;
        }
        final CriterionScore entry = entries.get(index);
        final TournesolCriterion style =
                TournesolCriteria.findExtraCriterion(entry.getCriteria());
        if (style != null) {
            descRow.title.setText(style.getLabelRes());
            descRow.text.setText(style.getDescriptionRes());
            descRow.root.setVisibility(View.VISIBLE);
            showMiniChart(descRow.miniChart, entry.getCriteria());
        }
    }

    private void showMiniChart(final LinearLayout miniChart, final String criteria) {
        miniChart.removeAllViews();
        final CriterionDistribution data = criteriaDistributions.get(criteria);
        if (data != null) {
            final View chart = createDistributionChart(
                    data.getBins(), data.getDistribution());
            chart.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(CHART_HEIGHT_DP)));
            miniChart.addView(chart);
            miniChart.setVisibility(View.VISIBLE);
        } else {
            miniChart.setVisibility(View.GONE);
        }
    }

    View createDistributionChart(final int[] bins, final int[] distribution) {
        if (!DistributionCurve.isDrawable(bins, distribution)) {
            return new View(context);
        }
        final View curveView = new DistributionCurveView(
                context, bins, distribution, dpToPx(3) / 2f);
        curveView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(CHART_HEIGHT_DP)));
        return curveView;
    }

    private int dpToPx(final float dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp,
                context.getResources().getDisplayMetrics());
    }
}

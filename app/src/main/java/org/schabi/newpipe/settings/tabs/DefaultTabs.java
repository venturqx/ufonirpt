package org.schabi.newpipe.settings.tabs;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;

import org.schabi.newpipe.R;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class DefaultTabs {
    public static final String DEFAULT_TAB_VALUE = Tab.Type.TOURNESOL.name();

    static final List<Tab> TABS = List.of(
            Tab.Type.LIVE.getTab(),
            Tab.Type.COMPARE.getTab(),
            Tab.Type.SUBSCRIPTIONS.getTab(),
            Tab.Type.BOOKMARKS.getTab(),
            Tab.Type.MANIFESTO.getTab());

    private static final List<Tab> TABS_AFTER_FIRST = TABS.subList(1, TABS.size());

    private static final Set<Tab.Type> SELECTABLE_FIRST_TYPES = EnumSet.of(
            Tab.Type.DEFAULT_KIOSK,
            Tab.Type.FEED,
            Tab.Type.SUBSCRIPTIONS,
            Tab.Type.BOOKMARKS,
            Tab.Type.TRENDING_PODCASTS,
            Tab.Type.TRENDING_GAMING,
            Tab.Type.TRENDING_MUSIC,
            Tab.Type.TRENDING_MOVIES,
            Tab.Type.TOURNESOL,
            Tab.Type.LIVE,
            Tab.Type.COMPARE);

    private DefaultTabs() { }

    public static List<Tab> forContext(@Nullable final Context context) {
        if (context == null) {
            return TABS;
        }

        final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        final String defaultTabKey = context.getString(R.string.default_tab_key);
        return forSelectedType(prefs.getString(defaultTabKey, DEFAULT_TAB_VALUE));
    }

    @Nullable
    public static Tab.Type selectableTypeFrom(@Nullable final String selectedType) {
        return SELECTABLE_FIRST_TYPES.stream()
                .filter(type -> type.name().equals(selectedType))
                .findFirst()
                .orElse(null);
    }

    static List<Tab> forSelectedType(@Nullable final String selectedType) {
        final Tab.Type selectable = selectableTypeFrom(selectedType);
        final Tab firstTab = (selectable == null ? Tab.Type.LIVE : selectable).getTab();

        return Stream.concat(Stream.of(firstTab), TABS_AFTER_FIRST.stream())
                .distinct()
                .collect(Collectors.toUnmodifiableList());
    }

    static List<Tab> dropRepeatedSelectableTabs(final List<Tab> tabs) {
        final Set<Tab.Type> seen = EnumSet.noneOf(Tab.Type.class);
        return tabs.stream()
                .filter(tab -> {
                    final Tab.Type type = Tab.typeFrom(tab.getTabId());
                    return !SELECTABLE_FIRST_TYPES.contains(type) || seen.add(type);
                })
                .collect(Collectors.toUnmodifiableList());
    }
}

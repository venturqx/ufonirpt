package org.schabi.newpipe.settings.tabs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class DefaultTabsTest {
    private static final List<String> DEFAULT_TAB_VALUES = List.of(
            "DEFAULT_KIOSK",
            "SUBSCRIPTIONS",
            "LIVE",
            "BOOKMARKS",
            "FEED",
            "TRENDING_PODCASTS",
            "TRENDING_GAMING",
            "TRENDING_MUSIC",
            "TRENDING_MOVIES",
            "TOURNESOL");

    @Test
    public void testDefaultTabsHaveNoDuplicatesAndSelectedTabFirst() {
        for (final String value : DEFAULT_TAB_VALUES) {
            final List<Tab> tabs = DefaultTabs.forSelectedType(value);

            assertEquals(value, Tab.Type.valueOf(value).getTab(), tabs.get(0));
            assertEquals(value, tabs.size(), tabs.stream().distinct().count());
        }
    }

    @Test
    public void testDefaultTabsExactLists() {
        final List<Tab> liveTabs = tabsOf(Tab.Type.LIVE, Tab.Type.COMPARE,
                Tab.Type.SUBSCRIPTIONS, Tab.Type.BOOKMARKS, Tab.Type.MANIFESTO);
        assertEquals(liveTabs, DefaultTabs.forSelectedType("LIVE"));
        assertEquals(liveTabs, TabsJsonHelper.getDefaultTabs());

        assertEquals(tabsOf(Tab.Type.TOURNESOL, Tab.Type.COMPARE,
                        Tab.Type.SUBSCRIPTIONS, Tab.Type.BOOKMARKS, Tab.Type.MANIFESTO),
                DefaultTabs.forSelectedType("TOURNESOL"));
    }

    @Test
    public void testDefaultTabsKeepOrderWhenSelectedTabWasAlreadyListed() {
        assertEquals(tabsOf(Tab.Type.SUBSCRIPTIONS, Tab.Type.COMPARE,
                        Tab.Type.BOOKMARKS, Tab.Type.MANIFESTO),
                DefaultTabs.forSelectedType("SUBSCRIPTIONS"));
        assertEquals(tabsOf(Tab.Type.BOOKMARKS, Tab.Type.COMPARE,
                        Tab.Type.SUBSCRIPTIONS, Tab.Type.MANIFESTO),
                DefaultTabs.forSelectedType("BOOKMARKS"));
        assertEquals(tabsOf(Tab.Type.COMPARE, Tab.Type.SUBSCRIPTIONS,
                        Tab.Type.BOOKMARKS, Tab.Type.MANIFESTO),
                DefaultTabs.forSelectedType("COMPARE"));
    }

    @Test
    public void testDefaultTabsFallBackToLive() {
        final List<Tab> liveTabs = DefaultTabs.forSelectedType("LIVE");

        assertEquals(liveTabs, DefaultTabs.forSelectedType(null));
        assertEquals(liveTabs, DefaultTabs.forSelectedType(""));
        assertEquals(liveTabs, DefaultTabs.forSelectedType("UNKNOWN"));
        assertEquals(liveTabs, DefaultTabs.forSelectedType("live"));
    }

    @Test
    public void testDefaultTabsAcceptExactlyTheSelectableTypes() {
        for (final Tab.Type type : Tab.Type.values()) {
            final String name = type.name();
            final boolean accepted = DEFAULT_TAB_VALUES.contains(name) || "COMPARE".equals(name);
            final Tab expectedFirst = accepted ? type.getTab() : Tab.Type.LIVE.getTab();

            assertEquals(name, expectedFirst, DefaultTabs.forSelectedType(name).get(0));
        }
    }

    @Test
    public void testSelectableTypeFromResolvesEveryDefaultTabValue() {
        for (final String value : DEFAULT_TAB_VALUES) {
            assertEquals(value, Tab.Type.valueOf(value), DefaultTabs.selectableTypeFrom(value));
        }
        assertEquals(Tab.Type.COMPARE, DefaultTabs.selectableTypeFrom("COMPARE"));
    }

    @Test
    public void testSelectableTypeFromIsNullForUnknownValues() {
        assertNull(DefaultTabs.selectableTypeFrom(null));
        assertNull(DefaultTabs.selectableTypeFrom(""));
        assertNull(DefaultTabs.selectableTypeFrom("UNKNOWN"));
        assertNull(DefaultTabs.selectableTypeFrom("live"));

        for (final Tab.Type type : Tab.Type.values()) {
            final String name = type.name();
            if (!DEFAULT_TAB_VALUES.contains(name) && !"COMPARE".equals(name)) {
                assertNull(name, DefaultTabs.selectableTypeFrom(name));
            }
        }
    }

    @Test
    public void testDefaultTabValueIsSelectable() {
        assertEquals(Tab.Type.TOURNESOL,
                DefaultTabs.selectableTypeFrom(DefaultTabs.DEFAULT_TAB_VALUE));
    }

    @Test
    public void testReadDropsRepeatedSelectableTabKeepingFirstOccurrence()
            throws TabsJsonHelper.InvalidJsonException {
        assertEquals(tabsOf(Tab.Type.SUBSCRIPTIONS, Tab.Type.COMPARE,
                        Tab.Type.BOOKMARKS, Tab.Type.MANIFESTO),
                readBack(tabsOf(Tab.Type.SUBSCRIPTIONS, Tab.Type.COMPARE,
                        Tab.Type.SUBSCRIPTIONS, Tab.Type.BOOKMARKS, Tab.Type.MANIFESTO)));
        assertEquals(tabsOf(Tab.Type.COMPARE, Tab.Type.SUBSCRIPTIONS,
                        Tab.Type.BOOKMARKS, Tab.Type.MANIFESTO),
                readBack(tabsOf(Tab.Type.COMPARE, Tab.Type.COMPARE,
                        Tab.Type.SUBSCRIPTIONS, Tab.Type.BOOKMARKS, Tab.Type.MANIFESTO)));
        assertEquals(tabsOf(Tab.Type.FEED, Tab.Type.SUBSCRIPTIONS, Tab.Type.BOOKMARKS),
                readBack(tabsOf(Tab.Type.FEED, Tab.Type.FEED,
                        Tab.Type.SUBSCRIPTIONS, Tab.Type.BOOKMARKS)));
    }

    @Test
    public void testReadDropsRepeatedSelectableTabAfterReordering()
            throws TabsJsonHelper.InvalidJsonException {
        assertEquals(tabsOf(Tab.Type.MANIFESTO, Tab.Type.BOOKMARKS, Tab.Type.COMPARE),
                readBack(tabsOf(Tab.Type.MANIFESTO, Tab.Type.BOOKMARKS,
                        Tab.Type.COMPARE, Tab.Type.BOOKMARKS)));
    }

    @Test
    public void testReadKeepsLegitimateEntries() throws TabsJsonHelper.InvalidJsonException {
        final Tab channel = new Tab.ChannelTab(666, "https://example.org", "testName");
        final Tab kiosk = new Tab.KioskTab(123, "trending_key");
        final Tab localPlaylist = new Tab.PlaylistTab(1L, "playlist");
        final Tab feedGroup = new Tab.FeedGroupTab(1L, "x", 123);

        final List<Tab> tabs = Arrays.asList(
                Tab.Type.TOURNESOL.getTab(), channel, channel, kiosk, kiosk,
                localPlaylist, localPlaylist, feedGroup, feedGroup,
                Tab.Type.BLANK.getTab(), Tab.Type.BLANK.getTab(),
                Tab.Type.MANIFESTO.getTab(), Tab.Type.MANIFESTO.getTab(),
                Tab.Type.COMPARE.getTab(), Tab.Type.SUBSCRIPTIONS.getTab());

        assertEquals(tabs, readBack(tabs));
    }

    private static List<Tab> readBack(final List<Tab> tabs)
            throws TabsJsonHelper.InvalidJsonException {
        return TabsJsonHelper.getTabsFromJson(null, TabsJsonHelper.getJsonToSave(tabs));
    }

    private static List<Tab> tabsOf(final Tab.Type... types) {
        return Arrays.stream(types).map(Tab.Type::getTab).collect(Collectors.toList());
    }
}

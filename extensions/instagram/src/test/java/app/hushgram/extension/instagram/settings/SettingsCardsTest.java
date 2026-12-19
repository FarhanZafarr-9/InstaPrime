/*
 * Copyright 2026 HushGram contributors
 * https://github.com/SysAdminDoc/HushGram
 */
package app.hushgram.extension.instagram.settings;

import static org.junit.Assert.*;
import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceScreen;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import app.hushgram.extension.shared.SettingsContextRule;
import app.hushgram.extension.shared.Utils;
import app.hushgram.extension.shared.settings.BaseSettings;
import app.hushgram.extension.shared.settings.PauseForTests;

/** Production navigation, real preference objects and native dialog choice behavior. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {28, 37}, qualifiers = "w320dp-h640dp-xhdpi")
@SuppressWarnings("deprecation")
public class SettingsCardsTest {
    @Rule public final SettingsContextRule settings = new SettingsContextRule();
    private ActivityController<Activity> controller;
    private HushgramPreferenceFragment page;

    @Before public void prepare() {
        RuntimeEnvironment.getApplication().getSharedPreferences(NewRowDots.FILE, 0).edit().clear().commit();
        RuntimeEnvironment.getApplication().getApplicationInfo().targetSdkVersion = 37;
        BaseSettings.PAUSED.save(false);
        PauseForTests.resume();
        BaseSettings.SAFE_MODE.save(false);
        HushgramPreferenceFragment.riskNoticeOffForTests = true;
        // The classic charcoal cards and category lines; BlackSettingsPageTest covers the black ones.
        Settings.SETTINGS_BLACK_LOOK.save(false);
        Settings.SHOW_ENABLE_ALL.save(true);
    }

    @After public void close() throws Exception {
        if (controller != null) controller.close();
        Utils.awaitBackgroundTasksForTests();
        PatchFamily.inBuildForTests = null;
        ScreenColors.shown = null;
        Settings.SETTINGS_BLACK_LOOK.resetToDefault();
        Settings.CATEGORY_PAGES.resetToDefault();
        Settings.DESCRIPTIONS_BEHIND_INFO.resetToDefault();
        Settings.SHOW_ENABLE_ALL.resetToDefault();
        app.hushgram.extension.shared.settings.preference.AbstractPreferenceFragment.restartPending.clear();
        DescriptionInfo.searching = false;
        Settings.SIGN_IN_NOTICE_HIDDEN.resetToDefault();
        Settings.START_ON_FOLLOWING.resetToDefault();
        Settings.ONLY_FOLLOWING.resetToDefault();
        Settings.LOGO_ON_FOLLOWING.resetToDefault();
        Settings.ACCENT_COLOR.resetToDefault();
        Settings.ACCENT_BADGES.resetToDefault();
        RuntimeEnvironment.setFontScale(1f);
        SettingsEntry.onClosedByUser();
    }

    private void open(EnumSet<PatchFamily> build) throws Exception {
        PatchFamily.inBuildForTests = build;
        controller = Robolectric.buildActivity(Activity.class).setup();
        page = new HushgramPreferenceFragment();
        controller.get().getFragmentManager().beginTransaction().add(android.R.id.content, page, "settings").commitNow();
        Utils.awaitBackgroundTasksForTests();
        ShadowLooper.idleMainLooper();
    }

    private SettingsNavigation model() throws Exception {
        Field field = HushgramPreferenceFragment.class.getDeclaredField("navigation");
        field.setAccessible(true);
        return (SettingsNavigation) field.get(page);
    }

    private SettingsNavigation.Node category(String title) throws Exception {
        for (SettingsNavigation.Node node : model().categories) if (title.contentEquals(node.title)) return node;
        throw new AssertionError("Missing category: " + title);
    }

    private void tap(Preference row) {
        assertNotNull(row);
        assertTrue(row.getOnPreferenceClickListener().onPreferenceClick(row));
        ShadowLooper.idleMainLooper();
    }

    @Test public void fullCatalogHasFocusedPagesAndEverySettingAppearsOnce() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        Set<Preference> placed = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<String> categoryIds = new java.util.HashSet<>();
        java.util.List<String> sizes = new java.util.ArrayList<>();
        for (SettingsNavigation.Node category : model().categories) {
            assertTrue("Duplicate category: " + category.title, categoryIds.add(category.id));
            java.util.List<SettingsNavigation.Node> pages = category.children.isEmpty()
                    ? java.util.List.of(category) : category.children;
            for (SettingsNavigation.Node leaf : pages) {
                sizes.add(category.title + " / " + leaf.title + ": " + leaf.rows.size());
                assertTrue(category.title + " / " + leaf.title + " is crowded: " + leaf.rows.size(),
                        leaf.rows.size() <= (leaf.parent == null ? 16 : 12));
                for (Preference row : leaf.rows) assertTrue("Duplicate row: " + row.getKey(), placed.add(row));
            }
        }
        System.out.println("Settings page sizes: " + sizes);
        for (SettingsNavigation.Node category : model().categories) {
            for (SettingsNavigation.Node child : category.children) {
                assertTrue(category.title + " / " + child.title + " is crowded: " + child.rows.size(),
                        child.rows.size() <= 12);
            }
        }
        assertTrue(model().destination(page.findPreference(Settings.PROFILE_HISTORY.key)).id.endsWith("::profile-history"));
        assertTrue(model().destination(page.findPreference(Settings.CALL_BLOCK_MODE.key)).id.endsWith("::calls"));
        assertTrue(model().destination(page.findPreference(Settings.UPLOAD_VIDEO_RESOLUTION.key)).id.endsWith("::uploads"));
    }

    @Test public void blackLookRepaintsTheOpenDialogAndListWithoutReopening() throws Exception {
        PatchFamily.inBuildForTests = EnumSet.allOf(PatchFamily.class);
        controller = Robolectric.buildActivity(Activity.class).setup().visible();
        SettingsDialog dialog = new SettingsDialog();
        dialog.show(controller.get().getFragmentManager(), "live_palette");
        controller.get().getFragmentManager().executePendingTransactions();
        Utils.awaitBackgroundTasksForTests();
        ShadowLooper.idleMainLooper();
        page = (HushgramPreferenceFragment) dialog.getChildFragmentManager()
                .findFragmentById(SettingsDialog.CONTAINER_ID);
        assertNotNull(page);
        View root = dialog.getView();
        ListView list = page.getView().findViewById(android.R.id.list);
        android.preference.SwitchPreference black = (android.preference.SwitchPreference)
                page.findPreference(Settings.SETTINGS_BLACK_LOOK.key);
        for (boolean enabled : new boolean[]{true, false}) {
            assertTrue(black.getOnPreferenceChangeListener().onPreferenceChange(black, enabled));
            black.setChecked(enabled);
            ShadowLooper.idleMainLooper();
            int expected = ScreenColors.forScreen(controller.get()).background;
            assertSame(root, dialog.getView());
            assertEquals(expected, ((android.graphics.drawable.ColorDrawable) root.getBackground()).getColor());
            assertEquals(expected, ((android.graphics.drawable.ColorDrawable) list.getBackground()).getColor());
            assertEquals(expected, ((android.graphics.drawable.ColorDrawable)
                    dialog.getDialog().getWindow().getDecorView().getBackground()).getColor());
        }
    }

    @Test public void rapidPageChangesAndBackLeaveNoAnimationOffset() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        controller.visible();
        View view = page.getView();
        view.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(960, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 640, 960);
        SettingsNavigation.Node feed = category("Feed");
        tap(feed.opener);
        tap(feed.children.get(0).opener);
        assertTrue(page.closeCategory());
        assertTrue(page.closeCategory());
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                .idleFor(1, java.util.concurrent.TimeUnit.SECONDS);
        ListView list = page.getView().findViewById(android.R.id.list);
        assertEquals("", page.currentPage());
        assertEquals(1f, list.getAlpha(), 0.001f);
        assertEquals(0f, list.getTranslationX(), 0.001f);
    }

    @Test public void enableAllIsOptionalAndHiddenByDefault() throws Exception {
        Settings.SHOW_ENABLE_ALL.resetToDefault();
        assertFalse(Settings.SHOW_ENABLE_ALL.savedValue());
        open(EnumSet.allOf(PatchFamily.class));
        SettingsNavigation.Node feed = category("Feed");
        SettingsNavigation.Node leaf = feed.children.stream().filter(n -> n.id.endsWith("::content")).findFirst().get();
        tap(leaf.opener);
        assertNull(page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.ENABLE_ALL_KEY));
        Settings.SHOW_ENABLE_ALL.save(true);
        page.refreshEnableAll();
        assertNotNull(page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.ENABLE_ALL_KEY));
        Settings.SHOW_ENABLE_ALL.save(false);
        page.refreshEnableAll();
        assertNull(page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.ENABLE_ALL_KEY));
        assertTrue(ConfigurationBackup.eligible().containsKey(Settings.SHOW_ENABLE_ALL.key));
        assertFalse(category("Settings entry").toggles().stream()
                .anyMatch(row -> Settings.SHOW_ENABLE_ALL.key.equals(row.getKey())));
    }

    @Test public void untitledSectionsKeepCountsAndDependentOptionsTogether() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        SettingsNavigation.Node notifications = category("Notifications");
        assertTrue(notifications.children.isEmpty());
        assertEquals(8, notifications.rows.size());
        assertTrue(notifications.sectionHeadings.isEmpty());
        assertTrue(SettingsNavigation.beginsSection(page.findPreference(Settings.HIDE_FOLLOW_BACK_SUGGESTIONS.key)));
        assertTrue(SettingsNavigation.beginsSection(page.findPreference(Settings.HIDE_NOTIFICATION_FEATURED.key)));
        assertFalse(SettingsNavigation.beginsSection(page.findPreference(Settings.GROUP_NOTIFICATIONS_BY_TYPE.key)));
        tap(notifications.opener);
        Preference start = page.findPreference(Settings.HIDE_NOTIFICATION_FEATURED.key);
        Preference before = notifications.rows.get(notifications.rows.indexOf(start) - 1);
        assertTrue(ScreenColors.opensCard(start));
        assertTrue(ScreenColors.closesCard(before));
        View visible = render(start);
        assertTrue("separation has real vertical space", visible.getPaddingTop() > render(before).getPaddingTop());
        for (SettingsNavigation.Node category : model().categories) {
            java.util.List<SettingsNavigation.Node> leaves = category.children.isEmpty()
                    ? java.util.List.of(category) : category.children;
            for (SettingsNavigation.Node leaf : leaves) {
                java.util.Map<String, Integer> positions = new java.util.HashMap<>();
                for (int i = 0; i < leaf.rows.size(); i++) positions.put(leaf.rows.get(i).getKey(), i);
                for (int i = 0; i < leaf.rows.size(); i++) {
                    app.hushgram.extension.shared.settings.Setting<?> setting =
                            app.hushgram.extension.shared.settings.Setting.getSettingFromPath(leaf.rows.get(i).getKey());
                    if (setting == null) continue;
                    for (app.hushgram.extension.shared.settings.Setting<?> parent : setting.getParentSettings()) {
                        Integer at = positions.get(parent.key);
                        if (at == null) continue;
                        for (int j = Math.min(at, i) + 1; j <= Math.max(at, i); j++) {
                            assertFalse("dependency split: " + setting.key, SettingsNavigation.beginsSection(leaf.rows.get(j)));
                        }
                    }
                }
            }
        }
    }

    @Test public void switchShowsRestartOnlyForAnUnappliedSavedState() throws Exception {
        Settings.ACCENT_COLOR.save(false);
        open(EnumSet.of(PatchFamily.ACCENT_COLOR));
        android.preference.SwitchPreference preference = (android.preference.SwitchPreference) page.findPreference(Settings.ACCENT_COLOR.key);
        assertFalse(((AnimatedSettingsSwitch) render(preference).findViewById(android.R.id.switch_widget)).restartPending());
        preference.setChecked(true);
        ShadowLooper.idleMainLooper();
        View row = render(preference);
        assertTrue(((AnimatedSettingsSwitch) row.findViewById(android.R.id.switch_widget)).restartPending());
        assertFalse(((TextView) row.findViewById(android.R.id.summary)).getText().toString().contains("Restart Instagram"));
        assertTrue("search keeps the original explanatory text", preference.getSummary().toString().contains("Restart Instagram"));
        android.view.accessibility.AccessibilityNodeInfo info = row.createAccessibilityNodeInfo();
        assertTrue(info.getContentDescription().toString().contains("Restart required"));
        preference.setChecked(false);
        ShadowLooper.idleMainLooper();
        assertFalse(((AnimatedSettingsSwitch) render(preference).findViewById(android.R.id.switch_widget)).restartPending());
        assertEquals("Keeps the speed until you restart Instagram.",
                AnimatedSettingsSwitch.compact("Keeps the speed until you restart Instagram. Restart Instagram to see the change."));
    }

    @Test @Config(sdk = 37) @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void previewUntitledSectionsAndRestartStates() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        SettingsNavigation.Node notifications = category("Notifications");
        tap(notifications.opener);
        LinearLayout preview = new LinearLayout(controller.get());
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setBackgroundColor(ScreenColors.current().background);
        for (Preference preference : notifications.rows) preview.addView(render(preference));
        for (int state = 0; state < 3; state++) {
            HushgramPreferenceFragment.Toggle preference = new HushgramPreferenceFragment.Toggle(controller.get());
            preference.setPersistent(false);
            preference.setKey(Settings.ACCENT_COLOR.key);
            preference.setTitle(state == 0 ? "Applied" : state == 1 ? "On, restart pending" : "Off, restart pending");
            preference.setSummary("Applies accent colors. Restart Instagram to see the change.");
            preference.setChecked(state != 2);
            if (state == 0) app.hushgram.extension.shared.settings.preference.AbstractPreferenceFragment.restartPending.clear();
            else app.hushgram.extension.shared.settings.preference.AbstractPreferenceFragment.restartPending.add(Settings.ACCENT_COLOR.key);
            preview.addView(render(preference));
        }
        int width = Math.round(360 * preview.getResources().getDisplayMetrics().density);
        preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        preview.layout(0, 0, width, preview.getMeasuredHeight());
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(width, preview.getHeight(), android.graphics.Bitmap.Config.ARGB_8888);
        preview.draw(new android.graphics.Canvas(bitmap));
        java.io.File root = new java.io.File(System.getProperty("user.dir"));
        while (!new java.io.File(root, "README.md").isFile() && root.getParentFile() != null) root = root.getParentFile();
        java.io.File folder = new java.io.File(root, ".mockups");
        folder.mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(folder, "settings-untitled-and-restart.png"))) {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
        }
        bitmap.recycle();
    }

    private View render(Preference preference) {
        View row = preference.getView(null, new FrameLayout(controller.get()));
        int width = Math.round(320 * row.getResources().getDisplayMetrics().density);
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        row.layout(0, 0, width, row.getMeasuredHeight());
        return row;
    }

    @Test public void homeGroupsStandardNavigationRowsUnderPlainHeadings() throws Exception {
        Settings.CATEGORY_PAGES.save(false);
        open(EnumSet.allOf(PatchFamily.class));
        assertEquals(24, model().categories.size());
        PreferenceScreen screen = page.getPreferenceScreen();
        String[] headings = {"Privacy and alerts", "Content", "People and chats", "App experience",
                "App tools", "Support and diagnostics"};
        int[] sizes = {3, 5, 3, 4, 5, 4};
        int index = 0;
        while (!(screen.getPreference(index) instanceof PreferenceCategory)) index++;
        for (int group = 0; group < headings.length; group++) {
            HushgramPreferenceFragment.Heading heading =
                    (HushgramPreferenceFragment.Heading) screen.getPreference(index++);
            assertEquals(headings[group], heading.getTitle().toString());
            assertFalse(heading.collapsible);
            for (int row = 0; row < sizes[group]; row++) {
                Preference opener = screen.getPreference(index++);
                assertTrue(opener instanceof HushgramPreferenceFragment.Row);
                assertEquals(row == 0, ScreenColors.opensCard(opener));
                assertEquals(row == sizes[group] - 1, ScreenColors.closesCard(opener));
            }
        }
        assertEquals(screen.getPreferenceCount(), index);
        for (SettingsNavigation.Node node : model().categories) {
            assertSame(node.opener, screen.findPreference(node.opener.getKey()));
            assertTrue(node.opener instanceof HushgramPreferenceFragment.Row);
            View row = render(node.opener);
            assertNotNull(row.findViewWithTag(ScreenColors.CHEVRON));
            assertTrue(row.getHeight() >= 64 * row.getResources().getDisplayMetrics().density);
        }
        assertNull(screen.findPreference("hushgram_view_toggle"));
        assertNull(screen.findPreference(Settings.CATEGORY_PAGES.key));
        assertEquals("", page.currentPage());
    }

    @Test public void smallCategoryOpensItsSettingsWithoutAnotherLevel() throws Exception {
        open(EnumSet.of(PatchFamily.FOLLOWING_FEED));
        SettingsNavigation.Node feed = category("Feed");
        assertTrue(feed.children.isEmpty());
        tap(feed.opener);
        assertEquals(feed.id, page.currentPage());
        assertNotNull(page.getPreferenceScreen().findPreference(Settings.START_ON_FOLLOWING.key));
        assertNull(page.getPreferenceScreen().findPreference(category("Fork info").opener.getKey()));
        assertTrue(page.closeCategory());
        assertEquals("", page.currentPage());
        assertFalse(page.closeCategory());
    }

    @Test public void longPressShowsAnOverviewWithoutOpeningTheCategory() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        SettingsNavigation.Node reels = category("Reels");
        ListView list = page.getView().findViewById(android.R.id.list);
        int position = -1;
        for (int i = 0; i < list.getCount(); i++) {
            if (list.getItemAtPosition(i) == reels.opener) {
                position = i;
                break;
            }
        }
        assertTrue(position >= 0);
        assertTrue(list.getOnItemLongClickListener().onItemLongClick(list, null, position, 0));
        AlertDialog dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(dialog.isShowing());
        assertEquals("", page.currentPage());
        dialog.dismiss();
        tap(reels.opener);
        assertEquals(reels.id, page.currentPage());
    }

    @Test public void longPressOverviewShowsADangerTagForTheCategoryAndItsSubcategory() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        Settings.VIEW_STORIES_ANONYMOUSLY.save(true);
        try {
            SettingsNavigation.Node stories = category("Stories");
            AlertDialog dialog = SettingsOverview.dialog(controller.get(), stories).show();
            List<TextView> tags = new ArrayList<>();
            collectDangerTags(dialog.getWindow().getDecorView(), tags);
            assertTrue("the overview carries the danger tag", tags.size() >= 2);
            for (TextView tag : tags) {
                String text = tag.getText().toString();
                assertTrue(text, text.startsWith("Danger settings: 1 of ") && text.endsWith(" on"));
            }
            dialog.dismiss();
        } finally {
            Settings.VIEW_STORIES_ANONYMOUSLY.resetToDefault();
        }
    }

    private static void collectDangerTags(View view, List<TextView> into) {
        if (view instanceof TextView && SettingsOverview.DANGER_TAG.equals(view.getTag())) {
            into.add((TextView) view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collectDangerTags(group.getChildAt(i), into);
        }
    }

    @Test public void largeCategoriesOpenSubpagesAndBackReturnsOneLevel() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        for (String title : new String[]{"Feed", "Reels", "Stories", "Tab bar", "Downloads", "Messages", "Profiles"}) {
            SettingsNavigation.Node category = category(title);
            assertTrue(title, category.children.size() >= 2);
            tap(category.opener);
            assertNull("No bulk toggle on a page of subcategories", page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.ENABLE_ALL_KEY));
            SettingsNavigation.Node leaf = category.children.get(0);
            assertNotNull(page.getPreferenceScreen().findPreference(leaf.opener.getKey()));
            assertNull(page.getPreferenceScreen().findPreference(leaf.rows.get(0).getKey()));
            tap(leaf.opener);
            long available = leaf.toggles().stream().filter(Preference::isEnabled).count();
            assertEquals(available >= 5,
                    page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.ENABLE_ALL_KEY) != null);
            assertEquals(leaf.id, page.currentPage());
            assertSame(leaf.rows.get(0), page.getPreferenceScreen().findPreference(leaf.rows.get(0).getKey()));
            assertTrue(page.closeCategory());
            assertEquals(category.id, page.currentPage());
            assertTrue(page.closeCategory());
            assertEquals("", page.currentPage());
        }
    }

    @Test public void everySettingHasExactlyOneDestinationAndKeepsItsObject() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        Set<Preference> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        int count = 0;
        for (SettingsNavigation.Node category : model().categories) {
            count += category.count();
            visit(category, visited);
        }
        assertTrue(count > 300);
        assertEquals(count, visited.size());
        for (Preference row : visited) {
            assertNotNull(model().destination(row));
            if (row.getKey() != null) assertSame(row, page.findPreference(row.getKey()));
        }
    }

    private void visit(SettingsNavigation.Node node, Set<Preference> visited) {
        assertTrue(node.rows.isEmpty() || node.children.isEmpty());
        for (Preference row : node.rows) assertTrue("Duplicate row: " + row.getKey(), visited.add(row));
        for (SettingsNavigation.Node child : node.children) { assertSame(node, child.parent); visit(child, visited); }
    }

    @Test public void searchResultOpensTheRightLeafWithoutChangingTheSetting() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        boolean before = Settings.START_ON_FOLLOWING.savedValue();
        Preference setting = page.findPreference(Settings.START_ON_FOLLOWING.key);
        SettingsNavigation.Node destination = model().destination(setting);
        page.searchSettings("Start Home on Following");
        Preference result = page.getPreferenceScreen().findPreference("hushgram_search_result_" + setting.getKey());
        assertNotNull(result);
        assertTrue(result.getSummary().toString().contains("Feed"));
        tap(result);
        assertEquals(destination.id, page.currentPage());
        assertSame(setting, page.getPreferenceScreen().findPreference(setting.getKey()));
        assertEquals(before, Settings.START_ON_FOLLOWING.savedValue());
        assertTrue(page.closeCategory());
        assertEquals(destination.parent.id, page.currentPage());
    }

    @Test public void descriptionInfoWorksWithPageNavigationAndSearch() throws Exception {
        Settings.DESCRIPTIONS_BEHIND_INFO.save(true);
        open(EnumSet.allOf(PatchFamily.class));
        assertNotNull(page.findPreference(Settings.DESCRIPTIONS_BEHIND_INFO.key));
        assertNull(page.findPreference(Settings.CATEGORY_PAGES.key));
        tap(category("Ads and privacy").opener);
        Preference setting = page.findPreference(Settings.HIDE_ADS.key);
        tap(model().destination(setting).opener);
        View row = render(setting);
        TextView title = row.findViewById(android.R.id.title);
        assertNotNull(row.findViewWithTag(DescriptionInfo.TAG));
        page.searchSettings("Hide ads");
        assertTrue(DescriptionInfo.searching);
        page.searchSettings("");
        assertFalse(DescriptionInfo.searching);
        assertSame(setting, page.getPreferenceScreen().findPreference(setting.getKey()));
        row = render(setting);
        title = row.findViewById(android.R.id.title);
        assertNotNull(row.findViewWithTag(DescriptionInfo.TAG));
    }

    @Test public void backClearsSearchBeforeLeavingItsSourcePage() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        SettingsNavigation.Node feed = category("Feed");
        tap(feed.opener);
        page.searchSettings("Hide ads");
        assertNotNull(page.getPreferenceScreen().findPreference("hushgram_search_result_" + Settings.HIDE_ADS.key));
        assertTrue(page.closeCategory());
        assertEquals(feed.id, page.currentPage());
        assertNotNull(page.getPreferenceScreen().findPreference(feed.children.get(0).opener.getKey()));
        assertTrue(page.closeCategory());
        assertEquals("", page.currentPage());
    }

    @Test public void nestedPageRestoresAfterActivityRecreation() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        SettingsNavigation.Node feed = category("Feed");
        tap(feed.opener);
        SettingsNavigation.Node leaf = feed.children.get(0);
        tap(leaf.opener);
        String id = page.currentPage();
        String key = leaf.rows.get(0).getKey();
        controller.recreate();
        ShadowLooper.idleMainLooper();
        page = (HushgramPreferenceFragment) controller.get().getFragmentManager().findFragmentByTag("settings");
        assertEquals(id, page.currentPage());
        assertNotNull(page.getPreferenceScreen().findPreference(key));
        assertTrue(page.closeCategory());
        assertEquals(feed.id, page.currentPage());
    }

    @Test public void rippleIsMaskedAndThumbHasBreathingRoom() throws Exception {
        open(EnumSet.of(PatchFamily.HIDE_ADS));
        tap(category("Ads and privacy").opener);
        View row = render(page.findPreference(Settings.HIDE_ADS.key));
        RippleDrawable ripple = (RippleDrawable) row.getBackground();
        assertNotNull(ripple.findDrawableByLayerId(android.R.id.mask));
        Switch toggle = row.findViewById(android.R.id.switch_widget);
        InsetDrawable thumb = (InsetDrawable) toggle.getThumbDrawable();
        assertTrue(thumb.getDrawable() instanceof SwitchThumb);
        float density = row.getResources().getDisplayMetrics().density;
        assertEquals(Math.round(20 * density), thumb.getDrawable().getIntrinsicHeight());
        assertEquals(Math.round(32 * density), toggle.getTrackDrawable().getIntrinsicHeight());
        Rect padding = new Rect();
        toggle.getTrackDrawable().getPadding(padding);
        assertEquals(Math.round(6 * density), padding.left);
        assertEquals(padding.left, padding.right);
        assertEquals(padding.left, padding.top);
        assertEquals(padding.top, padding.bottom);
    }

    @Test public void singleAndMultipleChoicesKeepNativeSelectionAndUseRoundedRows() throws Exception {
        open(EnumSet.of(PatchFamily.HIDE_ADS));
        for (boolean multiple : new boolean[]{false, true}) {
            boolean[] clicked = {false};
            AlertDialog.Builder builder = new AlertDialog.Builder(controller.get()).setTitle("Choose");
            if (multiple) builder.setMultiChoiceItems(new String[]{"First", "Second"}, new boolean[]{false, false},
                    (dialog, which, checked) -> clicked[0] = which == 1 && checked);
            else builder.setSingleChoiceItems(new String[]{"First", "Second"}, 0,
                    (dialog, which) -> clicked[0] = which == 1);
            AlertDialog dialog = builder.create();
            dialog.show();
            ScreenColors.current().paint(dialog);
            ListView list = dialog.getListView();
            View row = list.getAdapter().getView(1, null, list);
            assertTrue(row instanceof CheckedTextView);
            InsetDrawable background = (InsetDrawable) ((RippleDrawable) row.getBackground()).getDrawable(0);
            GradientDrawable surface = (GradientDrawable) background.getDrawable();
            assertEquals(ScreenColors.current().iconSurface, surface.getColor().getDefaultColor());
            assertEquals(ScreenColors.current().choiceSelected(), surface.getColor().getColorForState(
                    new int[]{android.R.attr.state_checked}, 0));
            assertNotEquals(ScreenColors.current().dialog, surface.getColor().getDefaultColor());
            assertTrue(((CheckedTextView) row).getCheckMarkDrawable() instanceof SelectionIndicator);
            assertNotNull(((RippleDrawable) row.getBackground()).findDrawableByLayerId(android.R.id.mask));
            list.performItemClick(row, 1, list.getAdapter().getItemId(1));
            assertTrue(clicked[0]);
            assertTrue(list.isItemChecked(1));
            dialog.dismiss();
        }
    }

    @Test public void dialogButtonsStackFullWidthAndPreserveDismissal() throws Exception {
        open(EnumSet.of(PatchFamily.HIDE_ADS));
        boolean[] clicked = {false};
        AlertDialog dialog = new AlertDialog.Builder(controller.get()).setTitle("Actions")
                .setPositiveButton("Save", (d, which) -> clicked[0] = true)
                .setNegativeButton("Cancel", null).setNeutralButton("Reset", null).create();
        dialog.show();
        ScreenColors.current().paint(dialog);
        ScreenColors.current().paint(dialog);
        Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        LinearLayout column = (LinearLayout) save.getParent();
        assertEquals(LinearLayout.VERTICAL, column.getOrientation());
        assertSame(column, dialog.getButton(AlertDialog.BUTTON_NEGATIVE).getParent());
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, save.getLayoutParams().width);
        assertEquals(3, column.getChildCount());
        save.performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(clicked[0]);
        assertFalse(dialog.isShowing());
    }

    @Test public void dependentSwitchRetainsItsChoiceWhenTheParentDisablesIt() throws Exception {
        Settings.START_ON_FOLLOWING.save(true);
        Settings.ONLY_FOLLOWING.save(true);
        open(EnumSet.of(PatchFamily.FOLLOWING_FEED));
        Preference child = page.findPreference(Settings.ONLY_FOLLOWING.key);
        Settings.START_ON_FOLLOWING.save(false);
        page.updateUIAvailability();
        Switch toggle = render(child).findViewById(android.R.id.switch_widget);
        assertFalse(toggle.isEnabled());
        assertTrue(toggle.isChecked());
        assertTrue(Settings.ONLY_FOLLOWING.savedValue());
        Settings.START_ON_FOLLOWING.save(true);
        page.updateUIAvailability();
        Switch restored = render(child).findViewById(android.R.id.switch_widget);
        assertTrue(restored.isEnabled());
        assertTrue(restored.isChecked());
    }

    @Test public void aHistoryRowWearsTheClockAndClearingOneKeepsTheBin() {
        String fallback = SettingsIcons.FEED;
        assertSame(SettingsIcons.UPDATES, SettingsIcons.forKey(Settings.VIEWING_HISTORY.key, fallback));
        assertSame(SettingsIcons.DELETE, SettingsIcons.forKey(HushgramPreferenceFragment.CLEAR_VIEWING_HISTORY, fallback));
        assertSame("an earlier word still wins", SettingsIcons.DOWNLOADS,
                SettingsIcons.forKey(HushgramPreferenceFragment.CLEAR_DOWNLOAD_HISTORY, fallback));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void disabledSwitchThumbStaysDistinctForBothSavedStates() throws Exception {
        open(EnumSet.of(PatchFamily.HIDE_ADS));
        for (boolean checked : new boolean[]{false, true}) {
            AnimatedSettingsSwitch toggle = new AnimatedSettingsSwitch(controller.get());
            toggle.setChecked(checked);
            toggle.setEnabled(false);
            float density = toggle.getResources().getDisplayMetrics().density;
            int width = Math.round(52 * density), height = Math.round(32 * density);
            toggle.setPadding(0, 0, 0, 0);
            toggle.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            toggle.layout(0, 0, width, height);
            android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(width, height,
                    android.graphics.Bitmap.Config.ARGB_8888);
            toggle.draw(new android.graphics.Canvas(bitmap));
            int thumbX = Math.round((checked ? 36 : 16) * density);
            int thumbColor = bitmap.getPixel(thumbX, Math.round(10 * density));
            int trackColor = bitmap.getPixel(Math.round(26 * density), Math.round(4 * density));
            assertEquals(ScreenColors.current().title, thumbColor);
            assertEquals(ScreenColors.current().switchOff, trackColor);
            assertTrue((android.graphics.Color.luminance(thumbColor) + 0.05f)
                    / (android.graphics.Color.luminance(trackColor) + 0.05f) >= 3);
            assertEquals(checked, toggle.isChecked());
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void navigationAndDescriptionsFitAtDoubleFontSize() throws Exception {
        RuntimeEnvironment.setFontScale(2f);
        open(EnumSet.allOf(PatchFamily.class));
        SettingsNavigation.Node feed = category("Feed");
        for (Preference preference : new Preference[]{feed.opener, feed.children.get(0).opener,
                page.findPreference(Settings.START_ON_FOLLOWING.key)}) {
            View row = render(preference);
            TextView title = row.findViewById(android.R.id.title);
            TextView summary = row.findViewById(android.R.id.summary);
            assertNotNull(title.getLayout());
            for (int i = 0; i < title.getLayout().getLineCount(); i++) assertEquals(0, title.getLayout().getEllipsisCount(i));
            assertEquals(Integer.MAX_VALUE, summary.getMaxLines());
            assertNull(summary.getEllipsize());
            assertTrue(summary.getLayout().getHeight() <= summary.getHeight());
            assertTrue(title.getHeight() + row.getPaddingTop() + row.getPaddingBottom() <= row.getHeight());
        }
    }

    @Test public void forkInfoIsFirstAndContainsForkUpstreamAndSupportLinks() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        SettingsNavigation.Node fork = category("Fork info");
        assertSame(fork, model().categories.get(0));
        assertNull(page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.REPORT_ROW_KEY));
        assertNull(page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.SUPPORT_ROW_KEY));
        tap(fork.opener);
        assertEquals(8, fork.rows.size());
        assertNotNull(page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.REPORT_ROW_KEY));
        assertNotNull(page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.SUPPORT_ROW_KEY));
        assertNull(page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.ENABLE_ALL_KEY));
        tap(page.findPreference("primegram_developer"));
        assertEquals("https://github.com/FarhanZafarr-9", org.robolectric.Shadows.shadowOf(controller.get()).getNextStartedActivity().getDataString());
        tap(page.findPreference("primegram_source"));
        assertEquals("https://github.com/FarhanZafarr-9/InstaPrime", org.robolectric.Shadows.shadowOf(controller.get()).getNextStartedActivity().getDataString());
        assertTrue(page.findPreference("primegram_upstream_developer").getSummary().toString().contains("HushGram"));
        assertTrue(page.findPreference("primegram_version").getSummary().toString().startsWith("InstaPrime"));
        assertEquals("InstaPrime settings", app.hushgram.extension.shared.L10n.t("HushGram settings"));
    }

    @Test public void spacingAndRippleMaskShareTheSameInsetBounds() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        View row = render(category("Fork info").opener);
        RippleDrawable ripple = (RippleDrawable) row.getBackground();
        ripple.setBounds(0, 0, row.getWidth(), row.getHeight());
        InsetDrawable content = (InsetDrawable) ripple.getDrawable(0);
        InsetDrawable mask = (InsetDrawable) ripple.findDrawableByLayerId(android.R.id.mask);
        assertEquals(android.graphics.drawable.LayerDrawable.PADDING_MODE_STACK, ripple.getPaddingMode());
        assertEquals(content.getDrawable().getBounds(), mask.getDrawable().getBounds());
        float density = row.getResources().getDisplayMetrics().density;
        assertEquals(Math.round(18 * density), content.getDrawable().getBounds().left);
        assertEquals(row.getWidth() - Math.round(18 * density), content.getDrawable().getBounds().right);
        assertEquals(0, content.getDrawable().getBounds().top);
        ListView list = page.getView().findViewById(android.R.id.list);
        assertEquals(Math.round(32 * density), list.getPaddingBottom());
        assertFalse(list.getClipToPadding());
    }

    @Test public void enableAllWorksOnANestedPageWithoutChangingOtherCategories() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        Preference target = page.findPreference(Settings.START_ON_FOLLOWING.key);
        SettingsNavigation.Node leaf = model().destination(target);
        tap(leaf.opener);
        android.preference.TwoStatePreference all = (android.preference.TwoStatePreference)
                page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.ENABLE_ALL_KEY);
        assertNotNull(all);
        assertFalse(all.isPersistent());
        boolean adsBefore = Settings.HIDE_ADS.savedValue();
        assertFalse(all.getOnPreferenceChangeListener().onPreferenceChange(all, true));
        for (android.preference.TwoStatePreference row : leaf.toggles()) assertTrue(row.getTitle().toString(), row.isChecked());
        assertEquals(adsBefore, Settings.HIDE_ADS.savedValue());
        all.getOnPreferenceChangeListener().onPreferenceChange(all, false);
        for (android.preference.TwoStatePreference row : leaf.toggles()) assertFalse(row.getTitle().toString(), row.isChecked());
    }

    @Test public void enableAllLeavesChoiceValuesAloneAndRespectsRejectedChanges() throws Exception {
        open(EnumSet.of(PatchFamily.ACCENT_COLOR));
        SettingsNavigation.Node layout = category("Layout");
        tap(layout.opener);
        assertNull(page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.ENABLE_ALL_KEY));
        Settings.ACCENT_COLOR.save(true);
        page.updateUIAvailability();
        Object hueBefore = Settings.ACCENT_HUE.savedValue();
        android.preference.TwoStatePreference refused = (android.preference.TwoStatePreference)
                page.getPreferenceScreen().findPreference(Settings.ACCENT_BADGES.key);
        refused.setChecked(false);
        refused.setOnPreferenceChangeListener((row, on) -> false);
        Preference all = page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.ENABLE_ALL_KEY);
        assertNotNull(all);
        all.getOnPreferenceChangeListener().onPreferenceChange(all, true);
        assertFalse(refused.isChecked());
        assertEquals(hueBefore, Settings.ACCENT_HUE.savedValue());
    }

    @Test public void settingsEntryUsesTheSuppliedInstaPrimeIcon() throws Exception {
        open(EnumSet.of(PatchFamily.HIDE_ADS));
        LinearLayout wrapper = (LinearLayout) SettingsScreenRow.above(new View(controller.get()));
        LinearLayout entry = (LinearLayout) wrapper.getChildAt(0);
        android.widget.ImageView image = (android.widget.ImageView) entry.getChildAt(0);
        assertSame(InstaPrimeIcon.bitmap(), ((android.graphics.drawable.BitmapDrawable) image.getDrawable()).getBitmap());
        assertEquals(512, InstaPrimeIcon.bitmap().getWidth());
        assertEquals(512, InstaPrimeIcon.bitmap().getHeight());
        assertTrue(((TextView) entry.getChildAt(1)).getText().toString().contains("InstaPrime"));
    }

    @Test public void restartNoticeHasADedicatedFullWidthAction() throws Exception {
        open(EnumSet.of(PatchFamily.HIDE_ADS));
        SettingsDialog dialog = new SettingsDialog();
        dialog.show(controller.get().getFragmentManager(), "restart_notice_test");
        controller.get().getFragmentManager().executePendingTransactions();
        ShadowLooper.idleMainLooper();
        dialog.showRestart(true);
        LinearLayout card = dialog.getView().findViewById(SettingsDialog.RESTART_ID);
        assertNotNull(card);
        assertEquals(View.VISIBLE, card.getVisibility());
        assertEquals("Restart to apply changes", ((TextView) card.getChildAt(0)).getText().toString());
        assertNull(((TextView) card.getChildAt(0)).getPaint().getShader());
        Button action = card.findViewById(SettingsDialog.RESTART_ACTION_ID);
        assertEquals("Restart now", action.getText().toString());
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, action.getLayoutParams().width);
        assertTrue(action.hasOnClickListeners());
        dialog.showRestart(false);
        assertEquals(View.GONE, card.getVisibility());
        dialog.dismiss();
    }

    @Test public void switchAnimationSurvivesPreferenceRebindingAndReplacement() throws Exception {
        open(EnumSet.of(PatchFamily.HIDE_ADS));
        HushgramPreferenceFragment.Toggle preference = (HushgramPreferenceFragment.Toggle)
                page.findPreference(Settings.HIDE_ADS.key);
        View row = render(preference);
        boolean before = preference.isChecked();
        assertEquals(before ? 1f : 0f, preference.motion.progress, 0.001f);
        // A row tap changes the preference; Android can discard its view during dependency refresh.
        preference.setChecked(!before);
        View replacement = render(preference);
        assertNotSame(row, replacement);
        Switch toggle = replacement.findViewById(android.R.id.switch_widget);
        assertTrue(toggle instanceof AnimatedSettingsSwitch);
        toggle.jumpDrawablesToCurrentState();
        android.animation.ValueAnimator animation = preference.motion.transition;
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            assertNotNull(animation);
            assertEquals(before ? 1f : 0f, preference.motion.progress, 0.001f);
            animation.setCurrentPlayTime(110);
            float halfway = preference.motion.progress;
            assertTrue(halfway > 0f && halfway < 1f);
            render(preference); // Another replacement must retain both animator and halfway state.
            assertSame(animation, preference.motion.transition);
            assertEquals(halfway, preference.motion.progress, 0.001f);
            // Rapid reversal starts at the current position, without a jump to either endpoint.
            preference.setChecked(before);
            render(preference);
            assertEquals(halfway, preference.motion.progress, 0.001f);
            preference.motion.transition.end();
            assertEquals(before ? 1f : 0f, preference.motion.progress, 0.001f);
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void instaPrimeMarkHasGentlyRoundedTransparentCorners() throws Exception {
        open(EnumSet.of(PatchFamily.HIDE_ADS));
        android.graphics.Bitmap icon = InstaPrimeIcon.bitmap();
        assertEquals(0, android.graphics.Color.alpha(icon.getPixel(0, 0)));
        assertEquals(0, android.graphics.Color.alpha(icon.getPixel(511, 511)));
        assertEquals(0, android.graphics.Color.alpha(icon.getPixel(10, 10)));
        assertEquals(255, android.graphics.Color.alpha(icon.getPixel(256, 256)));
        assertEquals(android.graphics.Color.WHITE, icon.getPixel(256, 20));
        java.io.File preview = new java.io.File("build/instaprime-icon-preview-" + Build.VERSION.SDK_INT + ".png");
        preview.getParentFile().mkdirs();
        try (java.io.FileOutputStream output = new java.io.FileOutputStream(preview)) {
            assertTrue(icon.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output));
        }
    }

    @Test public void wallpaperTokensFollowTheSystemPalette() throws Exception {
        open(EnumSet.of(PatchFamily.HIDE_ADS));
        ScreenColors colors = ScreenColors.current();
        if (Build.VERSION.SDK_INT >= 31) {
            assertEquals(controller.get().getColor(android.R.color.system_accent1_200), colors.accent);
            assertEquals(controller.get().getColor(android.R.color.system_neutral1_900), colors.dialog);
            assertNotEquals("The page has its own accent backdrop", android.graphics.Color.BLACK, colors.background);
            assertTrue("Rows are lighter than the page",
                    android.graphics.Color.luminance(colors.card) > android.graphics.Color.luminance(colors.background));
        } else assertEquals(ScreenColors.DEFAULT.card, colors.card);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void compactEnableAllFitsWithInfoAndProducesPreview() throws Exception {
        Settings.DESCRIPTIONS_BEHIND_INFO.save(true);
        open(EnumSet.allOf(PatchFamily.class));
        tap(category("Feed").opener);
        tap(model().destination(page.findPreference(Settings.START_ON_FOLLOWING.key)).opener);
        Preference all = page.getPreferenceScreen().findPreference(HushgramPreferenceFragment.ENABLE_ALL_KEY);
        assertNotNull(all);
        for (float scale : new float[]{1f, 2f}) {
            RuntimeEnvironment.setFontScale(scale);
            LinearLayout preview = new LinearLayout(controller.get());
            preview.setOrientation(LinearLayout.VERTICAL);
            preview.setBackgroundColor(ScreenColors.current().background);
            Preference normal = page.findPreference(Settings.HIDE_ADS.key);
            java.util.Map<PreferenceCategory, java.util.List<Preference>> fresh = new java.util.LinkedHashMap<>();
            fresh.put(new PreferenceCategory(controller.get()), java.util.Arrays.asList(normal));
            controller.get().getSharedPreferences(NewRowDots.FILE, 0).edit()
                    .putStringSet(NewRowDots.SEEN, new java.util.HashSet<>()).commit();
            NewRowDots.start(controller.get(), fresh);
            NewRowDots.opens(category("Ads and privacy").opener, category("Ads and privacy"));
            for (Preference setting : new Preference[]{all, normal, category("Ads and privacy").opener}) {
                View row = render(setting);
                preview.addView(row);
            }
            int width = Math.round(320 * controller.get().getResources().getDisplayMetrics().density);
            preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            preview.layout(0, 0, width, preview.getMeasuredHeight());
            View row = preview.getChildAt(0);
            View control = row.findViewById(android.R.id.switch_widget);
            View button = row.findViewWithTag(DescriptionInfo.TAG);
            assertNotNull(button);
            ViewGroup frame = (ViewGroup) control.getParent();
            assertTrue("switch fits frame horizontally", control.getRight() <= frame.getWidth());
            assertTrue("switch fits frame vertically", control.getBottom() <= frame.getHeight());
            android.graphics.Rect rect = new android.graphics.Rect();
            control.getDrawingRect(rect);
            ((ViewGroup) row).offsetDescendantRectToMyCoords(control, rect);
            assertTrue("switch stays inside row", rect.right <= row.getWidth() - row.getPaddingRight());
            assertTrue("switch stays above row bottom", rect.bottom <= row.getHeight());
            java.io.File root = new java.io.File(System.getProperty("user.dir"));
            while (!new java.io.File(root, "README.md").isFile() && root.getParentFile() != null) root = root.getParentFile();
            java.io.File folder = new java.io.File(root, ".mockups"); folder.mkdirs();
            android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(width, preview.getHeight(), android.graphics.Bitmap.Config.ARGB_8888);
            preview.draw(new android.graphics.Canvas(bitmap));
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(folder,
                    "settings-rows-api" + Build.VERSION.SDK_INT + "-font" + scale + ".png"))) {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
            }
            bitmap.recycle();
            NewRowDots.stop();
        }
        RuntimeEnvironment.setFontScale(1f);
    }

    @Test public void leavingNestedPageKeepsUnvisitedSiblingAndAncestorBadges() throws Exception {
        open(EnumSet.allOf(PatchFamily.class));
        SettingsNavigation.Node feed = category("Feed");
        SettingsNavigation.Node first = feed.children.get(0), second = feed.children.get(1);
        String firstKey = first.rows.stream().filter(row -> row.getKey() != null
                && app.hushgram.extension.shared.settings.Setting.getSettingFromPath(row.getKey()) != null)
                .findFirst().get().getKey();
        String secondKey = second.rows.stream().filter(row -> row.getKey() != null
                && app.hushgram.extension.shared.settings.Setting.getSettingFromPath(row.getKey()) != null)
                .findFirst().get().getKey();
        controller.close();
        android.content.SharedPreferences store = org.robolectric.RuntimeEnvironment.getApplication()
                .getSharedPreferences(NewRowDots.FILE, 0);
        Set<String> seen = new java.util.HashSet<>(store.getStringSet(NewRowDots.SEEN, new java.util.HashSet<>()));
        assertTrue(seen.remove(firstKey));
        assertTrue(seen.remove(secondKey));
        store.edit().putStringSet(NewRowDots.SEEN, seen).commit();
        open(EnumSet.allOf(PatchFamily.class));
        feed = category("Feed"); first = feed.children.get(0); second = feed.children.get(1);
        assertTrue(NewRowDots.freshRow(feed.opener));
        tap(feed.opener);
        assertTrue(NewRowDots.freshRow(first.opener));
        assertTrue(NewRowDots.freshRow(second.opener));
        tap(first.opener);
        assertTrue(page.closeCategory());
        assertFalse(NewRowDots.freshRow(first.opener));
        assertTrue(NewRowDots.freshRow(second.opener));
        assertTrue(NewRowDots.freshRow(feed.opener));
        assertTrue(page.closeCategory());
        assertTrue(NewRowDots.freshRow(feed.opener));
        assertFalse(store.getStringSet(NewRowDots.SEEN, new java.util.HashSet<>()).contains(secondKey));
    }
}

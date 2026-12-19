/*
 * Copyright 2026 Hushfacebook contributors
 * https://github.com/SysAdminDoc/Hushfacebook
 *
 * Modified for HushGram (Instagram), 2026.
 */
package app.hushgram.extension.instagram.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableContainer;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceGroup;
import android.preference.PreferenceScreen;
import android.preference.TwoStatePreference;
import android.text.TextUtils;
import android.util.SparseBooleanArray;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.Nullable;

import app.hushgram.extension.instagram.misc.AccentTheme;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import app.hushgram.extension.instagram.misc.GlassMenu;
import app.hushgram.extension.shared.Utils;
import app.hushgram.extension.shared.settings.preference.ImmediateAction;

/** Wallpaper-derived Material tonal surfaces for settings and runtime controls. */
public final class ScreenColors {
    public final boolean light;
    /**
     * Instagram's own settings look (#797): rows flat on the page with no cards, plain section
     * names and Instagram's pill switch.
     */
    public final boolean flat;
    /** The page, behind the title bar and every row. */
    public final int background;
    /** A dialog's surface. */
    public final int dialog;
    /** Row and dialog titles, the title bar and its back arrow. */
    public final int title;
    /** Row summaries and a dialog's message. */
    public final int summary;
    /**
     * A dialog field's placeholder. Quieter than {@link #summary}, so an example in an empty field
     * doesn't read as a value already saved, and still 4.5:1 on every surface.
     */
    public final int hint;
    /** Section titles. */
    public final int heading;
    /** A switch that's on, and the buttons of a dialog. */
    public final int accent;
    /** A switch that's off. */
    public final int switchOff;
    /** Grouped preference surfaces and control outlines. */
    public final int card;
    public final int outline;
    /** Tonal surface used by secondary controls. */
    public final int iconSurface;
    /** Text on the filled primary dialog action. */
    public final int onAccent;
    /** Calm validation feedback on the charcoal dialog surface. */
    public final int error;
    /**
     * The settings page's grouped cards and the search field (#970): a raised grey on the black
     * page and white on the light grey one, with no edge. Dialogs keep {@link #card}.
     */
    public final int rows;
    /** The hairline between two rows of one card. */
    public final int divider;
    /** The track of a switch that's on: a green the white knob reads on at 3.4:1. */
    public final int switchOn;

    /** The colours the screen on show was built with, or null for the black page. */
    @Nullable
    static volatile ScreenColors shown;
    public static final ScreenColors DEFAULT = new ScreenColors(false);
    /** Black cards and dialogs, for the black look (#455). */
    static final ScreenColors BLACK = new ScreenColors(true);
    /** The white page, cards and dialogs, for the light look while the settings show (#762). */
    static final ScreenColors LIGHT = new ScreenColors(false, true);
    /** Instagram's own settings look on its light screens, while the settings show (#797). */
    static final ScreenColors INSTAGRAM_LIGHT = instagram(false);
    /** Instagram's own settings look on its dark screens, while the settings show (#797). */
    static final ScreenColors INSTAGRAM_DARK = instagram(true);
    /** How many settings screens are up. The light look keeps to them. */
    private static final AtomicInteger SETTINGS_SCREENS = new AtomicInteger();
    /** Whether the Instagram screen the settings last opened over was dark, or null before they first opened. */
    @Nullable
    private static volatile Boolean instagramNight;

    /**
     * The colours to paint with now: the screen's own, or the white ones while Light settings page
     * is on and the settings show, or the black ones while Black settings page is on, or
     * {@link #DEFAULT}. Read each time, so a flip of the switch shows on the next bind.
     */
    public static ScreenColors current() {
        ScreenColors colors = shown;
        if (colors != null) return colors;
        if (Utils.settingsReady() && SETTINGS_SCREENS.get() > 0) return settingsPage();
        Context context = Utils.settingsReady() ? Utils.getContext() : null;
        return context == null ? DEFAULT : forScreen(context);
    }

    public int choiceSelected() {
        return choiceTone(25);
    }

    /** Raised surfaces remain distinguishable from the page, including the pure-black page. */
    public int popupSurface() { return mix(dialog, light ? Color.BLACK : Color.WHITE, 7); }
    public int snackbarSurface() { return mix(dialog, light ? Color.BLACK : Color.WHITE, 9); }

    private int choiceTone(int strength) {
        return mix(iconSurface, accent, strength);
    }

    /** The colours the settings screen shows in, whether or not it's up yet: the shortcut's cover takes them. */
    static ScreenColors settingsPage() {
        if (!Utils.settingsReady()) return DEFAULT;
        if (Settings.SETTINGS_INSTAGRAM_LOOK.savedValue()) return instagram();
        Context context = Utils.getContext();
        // Settings page follows dark mode (#930): white or dark as Instagram is, whatever Light says.
        boolean light = Settings.SETTINGS_FOLLOW_DARK_MODE.savedValue()
                ? !instagramIsNight() : Settings.SETTINGS_LIGHT_LOOK.savedValue();
        if (light) return light(context);
        return context == null ? (Settings.SETTINGS_BLACK_LOOK.savedValue() ? BLACK : DEFAULT) : forScreen(context);
    }

    /** The light look, taking its Material tones from [context] when there is one. */
    static ScreenColors light(@Nullable Context context) {
        return context == null ? LIGHT : new ScreenColors(context, false, true);
    }

    /** Instagram settings page's colours: dark or light as {@link #instagramIsNight} says. */
    static ScreenColors instagram() {
        boolean night = instagramIsNight();
        Context context = Utils.getContext();
        ScreenColors base = new ScreenColors(context, false, !night);
        int materialAccent = night ? base.accent : tone(context, "system_accent1_600", 0xFF6750A4);
        int onMaterialAccent = night ? base.onAccent : Color.WHITE;
        return new ScreenColors(base.light, base.background, base.dialog, base.title, base.summary, base.hint,
                materialAccent, materialAccent, base.switchOff, base.background, base.outline,
                base.iconSurface, onMaterialAccent, base.error);
    }

    /**
     * Whether the Instagram screen the settings last opened over was dark. Before they first open,
     * the app's own night mode decides.
     */
    private static boolean instagramIsNight() {
        Boolean night = instagramNight;
        if (night != null) return night;
        Context app = Utils.getContext();
        return app != null && night(app);
    }

    /**
     * Instagram's own colours for something put on one of its screens shown in [context], dark or
     * light as that screen is, such as the Search viewers bar in a story's viewer list (#833).
     */
    static ScreenColors instagramFor(Context context) {
        return night(context) ? INSTAGRAM_DARK : INSTAGRAM_LIGHT;
    }

    /**
     * From the settings screen and the shortcut's cover, with the Instagram screen they show over,
     * so Instagram settings page goes dark or light as Instagram is (#797). Instagram's own Dark
     * mode setting reaches its screens, not always the app's context.
     */
    static void followNight(@Nullable Context context) {
        if (context != null) instagramNight = night(context);
    }

    private static boolean night(Context context) {
        return (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    /** No screen seen yet. For tests. */
    static void forgetNightForTests() {
        instagramNight = null;
    }

    /**
     * From the settings screen's onCreate, before it builds anything, and its onStart after a stop:
     * the light look shows from here on. A dialog over one of Instagram's own screens, a story's
     * mention list or a lock, keeps the dark colours it was made in.
     */
    static void settingsOpened() {
        SETTINGS_SCREENS.incrementAndGet();
    }

    private static int mix(int base, int tint, int strength) {
        return Color.rgb(
                (Color.red(base) * (100 - strength) + Color.red(tint) * strength) / 100,
                (Color.green(base) * (100 - strength) + Color.green(tint) * strength) / 100,
                (Color.blue(base) * (100 - strength) + Color.blue(tint) * strength) / 100);
    }

    ScreenColors(boolean pureBlack) {
        this(null, pureBlack);
    }

    private ScreenColors(@Nullable Context context) {
        this(context, false);
    }

    ScreenColors(boolean pureBlack, boolean light) { this(null, pureBlack, light); }

    private ScreenColors(@Nullable Context context, boolean pureBlack) { this(context, pureBlack, false); }

    private ScreenColors(@Nullable Context context, boolean pureBlack, boolean light) {
        this.light = light;
        flat = false;
        // 4.9:1 on the dark cards and 3.4:1 on white, with the white knob at 3.4:1 on it.
        switchOn = 0xFF2E9E4C;
        if (light) {
            if (context != null) {
                // Material 3 light tones from the phone's wallpaper palette, with the old light
                // fallbacks on phones before Android 12 or where a tone is missing.
                background = tone(context, "system_neutral1_50", 0xFFF2F2F7);
                rows = tone(context, "system_neutral1_0", Color.WHITE);
                divider = tone(context, "system_neutral2_200", 0xFFC6C6C8);
                dialog = tone(context, "system_neutral1_0", Color.WHITE);
                title = tone(context, "system_neutral1_900", 0xFF0C1014);
                summary = tone(context, "system_neutral2_700", 0xFF5C5C5C);
                hint = tone(context, "system_neutral2_500", 0xFF6B6B6B);
                heading = tone(context, "system_accent1_600", 0xFF6750A4);
                accent = heading;
                switchOff = tone(context, "system_neutral2_500", 0xFF7A7F85);
                card = tone(context, "system_neutral2_100", 0xFFF2F3F5);
                outline = tone(context, "system_neutral2_300", 0xFFDBDBDB);
                iconSurface = tone(context, "system_neutral2_100", 0xFFE6E8EB);
                onAccent = Color.WHITE;
                error = tone(context, "system_error1_600", 0xFFBA1A1A);
                return;
            }
            // A light grey page under white cards (#970).
            background = 0xFFF2F2F7;
            rows = Color.WHITE;
            divider = 0xFFC6C6C8;
            dialog = Color.WHITE;
            // 19:1 on the page, 17:1 on the card.
            title = 0xFF0C1014;
            summary = 0xFF5C5C5C;
            // Quieter than the summary, so lighter here, and still 4.8:1 on the card.
            hint = 0xFF6B6B6B;
            // Material's baseline accent, darkened to read as text and icons on white.
            heading = 0xFF6750A4;
            accent = heading;
            // 4.0:1 on the white rows and 3.6:1 on the page, with the white knob at 4.0:1 on it.
            switchOff = 0xFF7A7F85;
            card = 0xFFF2F3F5;
            outline = 0xFFDBDBDB;
            iconSurface = 0xFFE6E8EB;
            onAccent = Color.WHITE;
            // Material 3's error at tone 40, 5.8:1 on the card.
            error = 0xFFBA1A1A;
            return;
        }
        // System tonal palettes follow the wallpaper without requesting wallpaper access.
        dialog = pureBlack ? Color.BLACK : tone(context, "system_neutral1_900", 0xFF211F26);
        title = tone(context, "system_neutral1_100", 0xFFE6E0E9);
        summary = tone(context, "system_neutral2_200", 0xFFCAC4D0);
        hint = tone(context, "system_neutral2_300", 0xFFB0A9B7);
        heading = tone(context, "system_accent1_200", 0xFFD0BCFF);
        accent = heading;
        int pageTone = pureBlack ? Color.BLACK : mix(mix(Color.BLACK, dialog, 60), AccentTheme.settingsAccent(heading), 13);
        background = mix(pageTone, Color.BLACK, 20);
        int neutralTrack = tone(context, "system_neutral2_500", 0xFF79747E);
        switchOff = pureBlack ? neutralTrack : mix(neutralTrack, title, 7);
        card = pureBlack ? Color.BLACK : mix(pageTone, title, 5);
        outline = tone(context, "system_neutral2_500", 0xFF79747E);
        iconSurface = tone(context, "system_neutral2_800", 0xFF322F35);
        onAccent = tone(context, "system_accent1_800", 0xFF381E72);
        rows = card;
        divider = outline;
        error = 0xFFFFB4AB;
    }

    private static int tone(@Nullable Context context, String name, int fallback) {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return fallback;
        int id = context.getResources().getIdentifier(name, "color", "android");
        return id == 0 ? fallback : context.getColor(id);
    }

    /** Every colour given, for Instagram's own look. */
    private ScreenColors(boolean light, int background, int dialog, int title, int summary, int hint, int heading,
            int accent, int switchOff, int card, int outline, int iconSurface, int onAccent, int error) {
        this.light = light;
        this.flat = true;
        this.background = background;
        this.dialog = dialog;
        this.title = title;
        this.summary = summary;
        this.hint = hint;
        this.heading = heading;
        this.accent = accent;
        this.switchOff = switchOff;
        this.card = card;
        this.outline = outline;
        this.iconSurface = iconSurface;
        this.onAccent = onAccent;
        this.error = error;
        // Instagram's look keeps its rows flat on the page, with its own switch colours.
        rows = card;
        divider = outline;
        switchOn = accent;
    }

    /**
     * Instagram's own settings colours, from its Prism palette (#797): its page, text, greys and
     * links, and its switch, near-black on white and near-white on dark. The rows sit on the page,
     * so the card is the page. Where Instagram's grey fell under the bars the other looks clear,
     * its accessible grey or the next shade stands in.
     */
    private static ScreenColors instagram(boolean night) {
        if (night) {
            return new ScreenColors(false, 0xFF0C1014, 0xFF191C1F, 0xFFF8F9F9, 0xFFA2AAB4, 0xFF8E95A0,
                    0xFF8593FF, 0xFFF8F9F9, 0xFF6F7680, 0xFF0C1014, 0xFF2B3036, 0xFF25292E, 0xFF0C1014, 0xFFFFB4AB);
        }
        return new ScreenColors(true, Color.WHITE, Color.WHITE, 0xFF0C1014, 0xFF6A717A, 0xFF6F7680,
                0xFF3849DA, 0xFF0C1014, 0xFF838993, Color.WHITE, 0xFFDBDFE4, 0xFFF3F5F7, Color.WHITE, 0xFFBA1A1A);
    }

    /**
     * A switch's knob while it's off, distinct from the off track by 3:1 or more. Instagram's is
     * white, as is the light look's on its grey track; the dark looks' is a light grey (#970).
     */
    int offThumb() {
        if (flat) return Color.WHITE;
        return title;
    }

    /**
     * [color], at Material's 38% on a disabled row. A plain colour replaced the theme's own
     * disabled state, so a row that ignored taps, such as Import while an export runs, looked
     * the same as one that would take them.
     */
    static ColorStateList dimmedWhenDisabled(int color) {
        int dimmed = (color & 0x00FFFFFF) | 0x61000000;
        return new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}}, new int[]{dimmed, color});
    }

    /**
     * [color] for a disabled row's summary, at 75%. The summary is where a greyed-out row says
     * what to turn on first, and at 38% it read at about 2:1 on the card. The title and switch
     * keep the 38% that shows the row is off.
     */
    static ColorStateList readableWhenDisabled(int color) {
        int dimmed = (color & 0x00FFFFFF) | 0xC0000000;
        return new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}}, new int[]{dimmed, color});
    }

    /**
     * A row's summary, readable when the row is off. On white, the grey summary at 75% fell to
     * about 3.7:1, so the light look dims its near-black title colour to 60% instead, about 5:1
     * on the card (#762).
     */
    ColorStateList disabledSummary() {
        if (!light) return readableWhenDisabled(summary);
        int dimmed = (title & 0x00FFFFFF) | 0x99000000;
        return new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}}, new int[]{dimmed, summary});
    }

    /** Native list navigation uses selected/activated as well as focused. Keep each visible. */
    ColorStateList interactionOutline(int normal) {
        return interactionOutline(normal, heading);
    }

    private ColorStateList interactionOutline(int normal, int focused) {
        return interactionOutline(normal, focused, (normal & 0x00FFFFFF) | (Math.round(Color.alpha(normal) * 0.38f) << 24));
    }

    private static ColorStateList interactionOutline(int normal, int focused, int disabled) {
        return new ColorStateList(new int[][]{
                {-android.R.attr.state_enabled}, {android.R.attr.state_focused},
                {android.R.attr.state_hovered}, {android.R.attr.state_selected},
                {android.R.attr.state_activated}, {android.R.attr.state_checked}, {}},
                new int[]{disabled, focused, focused, focused, focused, focused, normal});
    }

    /**
     * A card row's edge: the row's own colour until focus outlines it. A greyed-out row keeps that
     * colour too. Dimmed like other outlines, the half of the stroke outside the fill let the page
     * through as a dark seam over and under every greyed-out row.
     */
    ColorStateList rowOutline() {
        return interactionOutline(rows, heading, rows);
    }

    /** Content and mask share bounds; nesting would apply an inset twice to the ripple mask. */
    static RippleDrawable boundedRipple(ColorStateList colors, Drawable content, Drawable mask) {
        RippleDrawable ripple = new RippleDrawable(colors, content, mask);
        ripple.setPaddingMode(android.graphics.drawable.LayerDrawable.PADDING_MODE_STACK);
        return ripple;
    }

    static ColorStateList interactionRipple(int color) {
        return new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{Color.TRANSPARENT, (color & 0x00FFFFFF) | 0x33000000});
    }

    ColorStateList choiceFill() {
        int selected = choiceSelected();
        int focused = choiceTone(12);
        int selectedFocus = choiceTone(34);
        return new ColorStateList(new int[][]{
                {android.R.attr.state_checked, android.R.attr.state_focused},
                {android.R.attr.state_activated, android.R.attr.state_focused},
                {android.R.attr.state_checked}, {android.R.attr.state_activated},
                {android.R.attr.state_focused}, {android.R.attr.state_hovered}, {android.R.attr.state_selected}, {}},
                new int[]{selectedFocus, selectedFocus, selected, selected, focused, focused, focused, iconSurface});
    }

    /** Secondary actions use the primary text token. */
    int secondaryActionText() {
        return heading;
    }

    /** Wallpaper-derived Material tones, refreshed when opening the screen. */
    public static ScreenColors forScreen(Context context) {
        if (Utils.settingsReady() && SETTINGS_SCREENS.get() > 0) {
            if (Settings.SETTINGS_INSTAGRAM_LOOK.savedValue()) return instagram();
            if (Settings.SETTINGS_LIGHT_LOOK.savedValue()) return light(context);
        }
        return new ScreenColors(context,
                Utils.settingsReady() && Settings.SETTINGS_BLACK_LOOK.savedValue());
    }

    /** The framework theme rows and dialogs are built with, so what this class doesn't paint still reads. */
    int theme() {
        return light ? android.R.style.Theme_Material_Light_NoActionBar : android.R.style.Theme_Material_NoActionBar;
    }

    /**
     * {@link #theme()} of {@link #forScreen}, or of the colours on show: the light Material theme
     * under the light look, so what this class doesn't paint reads on white too.
     */
    static int themeFor(Context context) {
        ScreenColors colors = forScreen(context);
        return (colors == null ? current() : colors).theme();
    }

    /**
     * Dark status and navigation bar icons over the white page, light ones over the black. The
     * settings draw edge to edge, under both bars. Only once the window has its decor view, which
     * setContentView makes: before that, the insets controller throws, and making the decor here would
     * come before the dialog's own window features. A window without one is left for a later call.
     */
    @SuppressWarnings("deprecation")
    void paintBars(@Nullable Window window) {
        View decor = window == null ? null : window.peekDecorView();
        if (decor == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.view.WindowInsetsController bars = window.getInsetsController();
            if (bars == null) return;
            int both = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            bars.setSystemBarsAppearance(light ? both : 0, both);
            return;
        }
        int both = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        int now = decor.getSystemUiVisibility();
        decor.setSystemUiVisibility(light ? now | both : now & ~both);
    }

    /** A row's title and summary, its switch if it has one, and its chevron if a tap opens something. */
    void paintRow(View row, Preference preference) {
        boolean overview = preference.getParent() instanceof PreferenceScreen;
        TextView title = row.findViewById(android.R.id.title);
        if (title != null) {
            title.setTextColor(dimmedWhenDisabled(this.title));
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP,
                    "hushgram_status".equals(preference.getKey()) ? 14 : overview ? 15 : 16);
            // Instagram's rows name themselves in its regular weight.
            title.setTypeface(Typeface.create(flat ? "sans-serif" : "sans-serif-medium", Typeface.NORMAL));
            if (title.getParent() instanceof View) {
                View text = (View) title.getParent();
                text.setPadding(0, 0, 0, 0);
                text.setMinimumHeight(0);
            }
            // Across the row, so a switch's "?" sits by the switch and the badges line up down the
            // card (#970). Reset to defaults is a button: its name centred, in the heading blue.
            boolean reset = HushgramPreferenceFragment.RESET_ROW_KEY.equals(preference.getKey());
            ViewGroup.LayoutParams size = title.getLayoutParams();
            if (size != null && size.width != ViewGroup.LayoutParams.MATCH_PARENT) fillWidth(title);
            title.setGravity(reset ? android.view.Gravity.CENTER : android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
            title.setTextAlignment(reset ? View.TEXT_ALIGNMENT_GRAVITY : View.TEXT_ALIGNMENT_VIEW_START);
            if (reset) title.setTextColor(dimmedWhenDisabled(heading));
        }
        TextView summary = row.findViewById(android.R.id.summary);
        if (summary != null) {
            summary.setTextColor(disabledSummary());
            summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, overview ? 12 : 13);
            summary.setLineSpacing(0, 1);
            summary.setMaxLines(Integer.MAX_VALUE);
            summary.setEllipsize(null);
        }
        View widget = row.findViewById(android.R.id.switch_widget);
        if (widget instanceof Switch) {
            int danger = MetaSees.marked(preference) ? MetaSees.red(this) : 0;
            if (widget instanceof AnimatedSettingsSwitch) {
                AnimatedSettingsSwitch animated = (AnimatedSettingsSwitch) widget;
                animated.setColors(this);
                animated.setAccent(danger == 0 ? null : danger);
            }
            if (!(widget instanceof AnimatedSettingsSwitch) || flat) {
            int[][] states = {{-android.R.attr.state_enabled, android.R.attr.state_checked},
                    {-android.R.attr.state_enabled}, {android.R.attr.state_checked}, {}};
            Switch toggle = (Switch) widget;
            // Material 3 switches (#923) go with any of the looks, in its colours. Otherwise every
            // look draws the round knob in a pill (#970): green under a white knob while on, grey
            // under a lighter one while off. Instagram's look keeps its own colours.
            boolean material = Utils.settingsReady() && Settings.SETTINGS_MATERIAL_SWITCHES.savedValue();
            int active = danger != 0 ? danger : accent;
            int onTrack = danger != 0 ? danger : switchOn;
            toggle.setThumbDrawable(material ? materialThumb(row) : instagramThumb(row));
            toggle.setTrackDrawable(material ? materialTrack(row, states, active) : instagramTrack(row));
            toggle.setSwitchMinWidth(dp(row, INSTAGRAM_TRACK_WIDTH_DP));
            toggle.setSplitTrack(false);
            int handleOff = material ? switchOff : offThumb();
            toggle.setThumbTintList(new ColorStateList(states, new int[]{half(onAccent), half(handleOff), onAccent, handleOff}));
            // Material's track carries its own fill and outline for each state, so no tint goes over them.
            toggle.setTrackTintList(material ? null
                    : new ColorStateList(states, new int[]{half(onTrack), half(switchOff), onTrack, switchOff}));
            }
        }
        paintChevron(row, preference);
        ImageView icon = row.findViewById(android.R.id.icon);
        // Decoration: the row's title already says what it is, so a screen reader skips the icon.
        if (icon != null) icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (icon != null && preference.getIcon() != null) {
            // The main page's rows wear a coloured tile with the glyph in white (#970); every other
            // row keeps its line icon.
            int tile = CategoryTiles.color(preference);
            int size = tile != 0 ? CategoryTiles.TILE_DP : 24;
            ViewGroup.LayoutParams imageSize = icon.getLayoutParams();
            imageSize.width = dp(row, size);
            imageSize.height = dp(row, size);
            icon.setLayoutParams(imageSize);
            int glyph = tile != 0 ? dp(row, CategoryTiles.GLYPH_INSET_DP) : 0;
            icon.setPadding(glyph, glyph, glyph, glyph);
            icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            if (tile != 0) {
                icon.setImageTintList(ColorStateList.valueOf(Color.WHITE));
                icon.setBackground(CategoryTiles.tile(row.getContext(), tile));
                icon.setImageAlpha(preference.isEnabled() ? 0xFF : 0x80);
            } else {
                // Instagram's settings draw their icons in the text's colour.
                icon.setImageTintList(dimmedWhenDisabled(flat ? this.title : heading));
                icon.setBackground(null);
                icon.setImageAlpha(0xFF);
            }
            if (icon.getParent() instanceof ViewGroup) {
                ViewGroup frame = (ViewGroup) icon.getParent();
                frame.setPaddingRelative(0, 0, dp(row, 14), 0);
                ViewGroup.LayoutParams frameSize = frame.getLayoutParams();
                frameSize.width = dp(row, size + 14);
                frame.setLayoutParams(frameSize);
            }
        }
        paintSurface(row, preference, opensCard(preference), closesCard(preference));
        row.setForeground(null);
    }

    /** Instagram's switch (prism_switch_background_active and prism_switch_handle): a 52 by 32 pill. */
    static final int INSTAGRAM_TRACK_WIDTH_DP = 52;
    static final int INSTAGRAM_TRACK_HEIGHT_DP = 32;
    /** Its round handle, 24 across, 4 in from the pill's edge. */
    static final int INSTAGRAM_HANDLE_DP = 24;
    /**
     * The handle's side padding. Switch slides a thumb its width less this padding, so the handle
     * counts as 20 wide: two of them and the track's padding fill the 52 pill, and it travels 20.
     */
    private static final int INSTAGRAM_HANDLE_SIDE_DP = 2;

    /**
     * The round handle, kept at its own size in the middle of the pill's height so the pill shows
     * around it. An InsetDrawable reported its inset as optical insets, and Switch trims its track
     * by those, so the pill came out as tall as the handle with the handle over its end (#797). A
     * layer of a set size reports none. The tint list reaches the handle through the layer.
     */
    private static Drawable instagramThumb(View row) {
        GradientDrawable handle = new GradientDrawable();
        handle.setShape(GradientDrawable.OVAL);
        handle.setColor(Color.WHITE);
        LayerDrawable thumb = new LayerDrawable(new Drawable[]{handle});
        int size = dp(row, INSTAGRAM_HANDLE_DP);
        thumb.setLayerSize(0, size, size);
        thumb.setLayerGravity(0, Gravity.CENTER);
        int side = dp(row, INSTAGRAM_HANDLE_SIDE_DP);
        thumb.setPadding(side, 0, side, 0);
        return thumb;
    }

    /** The pill, with side padding that makes the handle stop 4 short of either end. */
    private static Drawable instagramTrack(View row) {
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(dp(row, INSTAGRAM_TRACK_HEIGHT_DP / 2));
        int width = dp(row, INSTAGRAM_TRACK_WIDTH_DP);
        pill.setSize(width, dp(row, INSTAGRAM_TRACK_HEIGHT_DP));
        pill.setColor(Color.WHITE);
        LayerDrawable track = new LayerDrawable(new Drawable[]{pill});
        // From the rounded pixel sizes, so two slid handles and this never come to more than the pill.
        int slid = dp(row, INSTAGRAM_HANDLE_DP) - 2 * dp(row, INSTAGRAM_HANDLE_SIDE_DP);
        int side = (width - 2 * slid) / 2;
        track.setPadding(side, 0, side, 0);
        return track;
    }

    /** Material 3's handle (#923): 16 across while off, 24 while on, in a 24 box so it slides as Instagram's does. */
    static final int MATERIAL_HANDLE_OFF_DP = 16;
    static final int MATERIAL_HANDLE_ON_DP = 24;
    /** The outline round Material 3's track. */
    static final int MATERIAL_OUTLINE_DP = 2;

    /**
     * Material 3's handle, small while off and full size while on. Both sizes sit centred in a box as
     * big as Instagram's handle, so the switch measures and slides the same, and the constant size
     * gives the switch a width to measure before it has said whether it's on.
     */
    private static Drawable materialThumb(View row) {
        StateListDrawable thumb = new StateListDrawable();
        thumb.addState(new int[]{android.R.attr.state_checked}, materialHandle(row, MATERIAL_HANDLE_ON_DP));
        thumb.addState(new int[]{}, materialHandle(row, MATERIAL_HANDLE_OFF_DP));
        Drawable.ConstantState shared = thumb.getConstantState();
        if (shared instanceof DrawableContainer.DrawableContainerState) {
            ((DrawableContainer.DrawableContainerState) shared).setConstantSize(true);
        }
        return thumb;
    }

    private static Drawable materialHandle(View row, int sizeDp) {
        GradientDrawable handle = new GradientDrawable();
        handle.setShape(GradientDrawable.OVAL);
        handle.setColor(Color.WHITE);
        LayerDrawable box = new LayerDrawable(new Drawable[]{handle});
        int boxSize = dp(row, INSTAGRAM_HANDLE_DP);
        int size = dp(row, sizeDp);
        int before = (boxSize - size) / 2;
        int after = boxSize - size - before;
        box.setLayerSize(0, size, size);
        box.setLayerInset(0, before, before, after, after);
        box.setLayerGravity(0, Gravity.CENTER);
        int side = dp(row, INSTAGRAM_HANDLE_SIDE_DP);
        box.setPadding(side, 0, side, 0);
        return box;
    }

    /**
     * Material 3's track: Instagram's 52 by 32 pill, filled in the accent with the same outline while
     * on, and while off an outline in the off colour, which the handle shares, round the row's own
     * surface. That colour clears 3:1 on every surface the look has; the darker icon surface under
     * it came to 2.9:1 on the black look. A switch on a row that takes no taps shows them all at
     * half strength.
     */
    private Drawable materialTrack(View row, int[][] states, int active) {
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(dp(row, INSTAGRAM_TRACK_HEIGHT_DP / 2));
        int width = dp(row, INSTAGRAM_TRACK_WIDTH_DP);
        pill.setSize(width, dp(row, INSTAGRAM_TRACK_HEIGHT_DP));
        pill.setColor(new ColorStateList(states, new int[]{half(active), Color.TRANSPARENT, active, Color.TRANSPARENT}));
        pill.setStroke(dp(row, MATERIAL_OUTLINE_DP),
                new ColorStateList(states, new int[]{half(active), half(switchOff), active, switchOff}));
        LayerDrawable track = new LayerDrawable(new Drawable[]{pill});
        int slid = dp(row, INSTAGRAM_HANDLE_DP) - 2 * dp(row, INSTAGRAM_HANDLE_SIDE_DP);
        int side = (width - 2 * slid) / 2;
        track.setPadding(side, 0, side, 0);
        return track;
    }

    /**
     * Whether [preference] is the top row of the card it sits in. A section's rows share one card.
     * On the page itself, the rows that open each category's page share one too, and Report a
     * problem joins the About row it follows; If your account gets suspended, Support HushGram and
     * every other row there is a card of its own, but for the pairs {@link #sharesCard} names.
     */
    static boolean opensCard(Preference preference) {
        PreferenceGroup parent = preference.getParent();
        if (parent == null) return true;
        int at = indexIn(parent, preference);
        if (at <= 0) return true;
        return !(parent instanceof PreferenceCategory) && !sharesCard(parent.getPreference(at - 1), preference);
    }

    /** Whether [preference] is the bottom row of its card. */
    static boolean closesCard(Preference preference) {
        PreferenceGroup parent = preference.getParent();
        if (parent == null) return true;
        int at = indexIn(parent, preference);
        if (at < 0 || at == parent.getPreferenceCount() - 1) return true;
        return !(parent instanceof PreferenceCategory) && !sharesCard(preference, parent.getPreference(at + 1));
    }

    /**
     * Two neighbours on the page itself that draw as one card: both open a page, or Report a
     * problem follows a page's row, or Import follows Export (#984), or the two view switches sit
     * together (#970). If your account gets suspended and Support HushGram, last, are cards of
     * their own.
     */
    private static boolean sharesCard(Preference above, Preference below) {
        if (SettingsNavigation.beginsSection(below)) return false;
        if (isTopControl(above) || isTopControl(below)) return false;
        return true;
    }

    private static boolean isTopControl(Preference row) {
        if (row instanceof HushgramPreferenceFragment.Heading
                && !((HushgramPreferenceFragment.Heading) row).collapsible) return true;
        String key = row.getKey();
        return "hushgram_settings_search".equals(key) || HushgramPreferenceFragment.ENABLE_ALL_KEY.equals(key)
                || "hushgram_status".equals(key)
                || HushgramPreferenceFragment.SIGN_IN_NOTICE_KEY.equals(key);
    }

    /** Show all settings as a list, and Show categories as a grid. */
    private static boolean viewSwitch(Preference preference) {
        String key = preference.getKey();
        return HushgramPreferenceFragment.VIEW_TOGGLE_KEY.equals(key) || HushgramPreferenceFragment.GRID_TOGGLE_KEY.equals(key);
    }

    private static boolean report(Preference preference) {
        return HushgramPreferenceFragment.REPORT_ROW_KEY.equals(preference.getKey());
    }

    /** Export and Import HushGram settings. */
    private static boolean backup(Preference preference) {
        String key = preference.getKey();
        return HushgramPreferenceFragment.EXPORT_ROW_KEY.equals(key) || HushgramPreferenceFragment.IMPORT_ROW_KEY.equals(key);
    }

    private static boolean opensPage(Preference preference) {
        String key = preference.getKey();
        return key != null && key.startsWith(HushgramPreferenceFragment.CATEGORY_ROW_KEY);
    }

    /** Where [preference] stands among the rows [group] shows, which it keeps in their order. */
    private static int indexIn(PreferenceGroup group, Preference preference) {
        for (int i = 0; i < group.getPreferenceCount(); i++) if (group.getPreference(i) == preference) return i;
        return -1;
    }

    /**
     * A card's outer corners (#970). The rows inside one meet square, with a hairline between
     * them, so the card reads as one piece.
     */
    static final int CARD_RADIUS_DP = 14;
    static final int JOIN_RADIUS_DP = 0;
    /** How far a card keeps from either side of the screen. */
    static final int CARD_SIDE_DP = 18;

    /**
     * Group boundaries follow the visible rows, including a filtered search result. A card's rows
     * join with square corners and a hairline where they meet, and round ones at its top and
     * bottom, on the main page as on a category's (#650, #970). The card has no edge of its own;
     * a keyboard's focus still outlines the row it's on. The card's height is the row's: its text
     * wraps at any font size and the row grows to fit.
     */
    void paintSurface(View row, Preference preference, boolean first, boolean last) {
        boolean overview = preference.getParent() instanceof PreferenceScreen;
        if (flat) {
            paintFlat(row, preference, overview);
            return;
        }
        boolean category = preference instanceof HushgramPreferenceFragment.Heading;
        boolean expanded = category && ((HushgramPreferenceFragment.Heading) preference).expanded;
        float top = dp(row, category || first ? 12 : 4);
        float bottom = dp(row, category || last ? 12 : 4);
        GradientDrawable surface = new GradientDrawable();
        int fill = expanded ? iconSurface : rows;
        if (NewRowDots.freshRow(preference)) fill = Color.rgb(
                (Color.red(fill) * 94 + Color.red(accent) * 6) / 100,
                (Color.green(fill) * 94 + Color.green(accent) * 6) / 100,
                (Color.blue(fill) * 94 + Color.blue(accent) * 6) / 100);
        surface.setColor(fill);
        surface.setStroke(dp(row, 2), interactionOutline(Color.TRANSPARENT));
        surface.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
        int side = dp(row, 18);
        boolean afterSearch = false;
        PreferenceGroup parent = preference.getParent();
        if (parent != null) {
            int at = indexIn(parent, preference);
            afterSearch = at > 0 && ("hushgram_settings_search".equals(parent.getPreference(at - 1).getKey())
                    || HushgramPreferenceFragment.ENABLE_ALL_KEY.equals(parent.getPreference(at - 1).getKey()));
        }
        int above = SettingsNavigation.beginsSection(preference) ? dp(row, 12)
                : category || afterSearch ? dp(row, 8) : 0;
        Drawable inset = new InsetDrawable(surface, side, above, side, dp(row, 1));
        Drawable mask = new InsetDrawable(surface.getConstantState().newDrawable().mutate(),
                side, above, side, dp(row, 1));
        row.setBackground(preference.isSelectable()
                ? boundedRipple(interactionRipple(heading), inset, mask).mutate() : inset);
        // Explicit padding after the inset background prevents its padding from moving the text.
        int horizontal = 36;
        boolean enableAll = HushgramPreferenceFragment.ENABLE_ALL_KEY.equals(preference.getKey());
        int vertical = enableAll ? 12 : 10;
        row.setPaddingRelative(dp(row, horizontal), dp(row, vertical) + above,
                dp(row, horizontal), dp(row, vertical + 1));
        row.setMinimumHeight(dp(row, "hushgram_view_toggle".equals(preference.getKey()) ? 48
                : "hushgram_status".equals(preference.getKey()) ? 56 : enableAll ? 64 : opensPage(preference) ? 68 : 60));
    }

    /** Instagram's rows reach from edge to edge, with its 16 at each side. */
    static final int FLAT_SIDE_DP = 16;

    /**
     * A row the way Instagram's settings draw one (#797): on the page itself, edge to edge, no card
     * and no edge. The surface is still an inset under the ripple, so a keyboard's focus draws its
     * outline round the row the same way, and nothing else.
     */
    private void paintFlat(View row, Preference preference, boolean overview) {
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(card);
        surface.setStroke(dp(row, 2), interactionOutline(Color.TRANSPARENT));
        Drawable inset = new InsetDrawable(surface, 0);
        row.setBackground(preference.isSelectable()
                ? new RippleDrawable(interactionRipple(title), inset, null).mutate() : inset);
        int vertical = overview ? 10 : 12;
        row.setPaddingRelative(dp(row, FLAT_SIDE_DP), dp(row, vertical), dp(row, FLAT_SIDE_DP), dp(row, vertical));
        row.setMinimumHeight(dp(row, "hushgram_view_toggle".equals(preference.getKey())
                || "hushgram_grid_toggle".equals(preference.getKey()) ? 48 : 56));
    }

    /** A section title. */
    void paintGroupLabel(View row) {
        paintHeading(row);
    }

    void paintHeading(View row) {
        TextView title = row.findViewById(android.R.id.title);
        row.setForeground(null);
        if (flat) {
            if (title != null) {
                title.setTextColor(summary);
                title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                title.setLetterSpacing(0);
                title.setAllCaps(false);
            }
            row.setPaddingRelative(dp(row, FLAT_SIDE_DP), dp(row, 20), dp(row, FLAT_SIDE_DP), dp(row, 8));
            return;
        }
        if (title != null) {
            title.setTextColor(heading);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            title.setLetterSpacing(0.055f);
            title.setAllCaps(true);
        }
        row.setPaddingRelative(dp(row, 22), dp(row, 20), dp(row, 22), dp(row, 8));
    }

    /** Marks the chevron a row was given, so a recycled row's can be found and taken off. */
    static final String CHEVRON = "hushgram_chevron";

    /**
     * Whether a tap on [preference] opens something: a dialog, a file picker, the browser. A
     * switch says what a tap does with its switch, and a row that acts the moment it's tapped
     * goes without a chevron, as the shared ImmediateAction asks, so the chevron keeps one meaning.
     */
    static boolean opensSomething(Preference preference) {
        return preference.isSelectable() && !(preference instanceof TwoStatePreference)
                && !(preference instanceof ImmediateAction && ((ImmediateAction) preference).actsOnTap());
    }

    /**
     * The chevron at the end of every row a tap opens something from. Only its title's colour set
     * such a row apart before, which is how "Licenses" and "Version" looked alike (WCAG 1.4.1). It
     * sits in the row's widget frame, where a switch row keeps its switch. Rows are recycled, and
     * one Row class draws plain lines too, so a row that shouldn't have one has it taken off.
     */
    private void paintChevron(View row, Preference preference) {
        View found = row.findViewById(android.R.id.widget_frame);
        if (!(found instanceof ViewGroup)) return;
        ViewGroup frame = (ViewGroup) found;
        View chevron = frame.findViewWithTag(CHEVRON);
        if (!opensSomething(preference)) {
            if (chevron != null) {
                frame.removeView(chevron);
                // Preference hides an empty frame only when it builds the row, which a recycled row
                // skips, and an empty frame still takes its padding's width from the text.
                if (frame.getChildCount() == 0) frame.setVisibility(View.GONE);
            }
            return;
        }
        ImageView image;
        if (chevron instanceof ImageView) {
            image = (ImageView) chevron;
        } else {
            image = new ImageView(row.getContext());
            image.setTag(CHEVRON);
            // The row already tells a screen reader it's a button; the shape adds nothing to hear.
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            frame.addView(image, new LinearLayout.LayoutParams(dp(row, 16), dp(row, 24)));
        }
        Drawable drawn = image.getDrawable();
        // A category that opens a page of its own points on to it, as the redesign draws it (#970);
        // one that opens under its row points down, and up while it's open. If your account gets
        // suspended always opens under its row.
        int direction = 0;
        boolean inPlace = HushgramPreferenceFragment.SUSPENDED_KEY.equals(preference.getKey())
                || !(Utils.settingsReady() && HushgramPreferenceFragment.ownPages());
        if (preference instanceof HushgramPreferenceFragment.Heading && inPlace) {
            direction = ((HushgramPreferenceFragment.Heading) preference).expanded ? -1 : 1;
        }
        if (!(drawn instanceof Chevron) || ((Chevron) drawn).color != summary
                || ((Chevron) drawn).direction != direction) {
            image.setImageDrawable(new Chevron(summary, dp(row, 2), direction));
        }
        image.setEnabled(preference.isEnabled());
        frame.setVisibility(View.VISIBLE);
    }

    /**
     * A chevron drawn in code, since Instagram's APK gives the patch no resource for one. It points the way
     * the row reads, so it mirrors in a right-to-left layout, and it dims with its row.
     */
    static final class Chevron extends Drawable {
        /** The colour it's drawn in on a row that can be tapped now. */
        final int color;
        /** Zero follows reading direction; positive opens down, negative collapses up. */
        final int direction;
        private final ColorStateList colors;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        Chevron(int color, float stroke) {
            this(color, stroke, 0);
        }

        Chevron(int color, float stroke, int direction) {
            this.color = color;
            this.direction = direction;
            colors = dimmedWhenDisabled(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(color);
        }

        /**
         * One arm's end, the tip and the other arm's end, as x and y pairs. The tip is at the end
         * the row reads towards: the right, or the left in a right-to-left layout. Material's own
         * chevron is 4.6 dp wide and 9.2 dp tall in a 24 dp icon, and this keeps that shape.
         */
        float[] points() {
            Rect bounds = getBounds();
            float half = bounds.height() * 0.19f;
            float reach = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -half / 2 : half / 2;
            float x = bounds.exactCenterX();
            float y = bounds.exactCenterY();
            if (direction != 0) {
                float tip = half / 2 * direction;
                return new float[]{x - half, y - tip, x, y + tip, x + half, y - tip};
            }
            return new float[]{x - reach, y - half, x + reach, y, x - reach, y + half};
        }

        /** The colour it draws in now, which follows its row's state. */
        int currentColor() {
            return paint.getColor();
        }

        @Override
        public void draw(Canvas canvas) {
            float[] at = points();
            path.rewind();
            path.moveTo(at[0], at[1]);
            path.lineTo(at[2], at[3]);
            path.lineTo(at[4], at[5]);
            canvas.drawPath(path, paint);
        }

        @Override
        public boolean isAutoMirrored() {
            return true;
        }

        @Override
        public boolean onLayoutDirectionChanged(int layoutDirection) {
            invalidateSelf();
            return true;
        }

        @Override
        public boolean isStateful() {
            return true;
        }

        @Override
        protected boolean onStateChange(int[] state) {
            int now = colors.getColorForState(state, color);
            if (now == paint.getColor()) return false;
            paint.setColor(now);
            invalidateSelf();
            return true;
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter filter) {
            paint.setColorFilter(filter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** Recovery is a choice, not another pair of settings rows. */
    private void paintRecoveryAction(View row, boolean primary) {
        TextView title = row.findViewById(android.R.id.title);
        if (title != null) {
            title.setTextColor(dimmedWhenDisabled(primary ? onAccent : secondaryActionText()));
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setGravity(android.view.Gravity.CENTER);
            // Centred by gravity, which a start alignment from showAllText would override.
            title.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            ViewGroup.LayoutParams size = title.getLayoutParams();
            size.width = ViewGroup.LayoutParams.MATCH_PARENT;
            title.setLayoutParams(size);
        }
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(primary ? dimmedWhenDisabled(accent) : ColorStateList.valueOf(Color.TRANSPARENT));
        surface.setCornerRadius(dp(row, 12));
        surface.setStroke(dp(row, 2), interactionOutline(primary ? accent : outline,
                primary ? onAccent : heading));
        row.setBackground(boundedRipple(interactionRipple(primary ? onAccent : heading),
                new InsetDrawable(surface, dp(row, 18), dp(row, 4), dp(row, 18), dp(row, 4)), null).mutate());
        row.setMinimumHeight(dp(row, 56));
        row.setPadding(dp(row, 32), dp(row, 8), dp(row, 32), dp(row, 8));
    }

    static void recoveryMessage(View row) {
        ScreenColors palette = forScreen(row.getContext());
        if (palette == null) palette = current();
        HushgramPreferenceFragment.showAllText(row);
        TextView title = row.findViewById(android.R.id.title);
        TextView summary = row.findViewById(android.R.id.summary);
        // Centred across the row: text wrapped to its own width has nothing to centre in.
        if (title != null) {
            fillWidth(title);
            title.setGravity(android.view.Gravity.CENTER);
            // Centred by gravity, which a start alignment from showAllText would override.
            title.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            title.setTextSize(22);
            title.setTextColor(palette.title);
            title.setTypeface(Typeface.create("sans-serif-medium", 0));
            Drawable icon = SettingsIcons.icon(row.getContext(), SettingsIcons.ABOUT, palette.heading);
            icon.setBounds(0, 0, dp(row, 56), dp(row, 56));
            title.setCompoundDrawablesRelative(null, icon, null, null);
            title.setCompoundDrawablePadding(dp(row, 24));
        }
        if (summary != null) {
            fillWidth(summary);
            summary.setGravity(android.view.Gravity.CENTER);
            summary.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            summary.setTextColor(palette.summary);
            summary.setTextSize(16);
            summary.setPadding(0, dp(row, 12), 0, 0);
        }
        row.setPadding(dp(row, 32), dp(row, 100), dp(row, 32), dp(row, 56));
    }

    private static void fillWidth(View text) {
        ViewGroup.LayoutParams size = text.getLayoutParams();
        if (size == null) return;
        size.width = ViewGroup.LayoutParams.MATCH_PARENT;
        text.setLayoutParams(size);
    }

    /** A dialog on show: its surface, title, message, real list choices, buttons and text field. */
    void paint(@Nullable AlertDialog dialog) {
        if (dialog == null) return;
        Window window = dialog.getWindow();
        if (window != null) {
            if (GlassMenu.glassDialogs()) {
                // Glass dialogs (#1075): the menus' glass, over this look's own dialog surface.
                GlassMenu.dialogPane(window, this.dialog);
            } else {
                GradientDrawable panel = new GradientDrawable();
                panel.setColor(this.dialog);
                panel.setCornerRadius(dp(window.getDecorView(), 12));
                window.setBackgroundDrawable(panel);
            }
            int width = Math.min(dialog.getContext().getResources().getDisplayMetrics().widthPixels
                    - dp(window.getDecorView(), 32), dp(window.getDecorView(), 560));
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        @SuppressWarnings("DiscouragedApi")
        int titleId = dialog.getContext().getResources().getIdentifier("alertTitle", "id", "android");
        TextView title = titleId == 0 ? null : dialog.findViewById(titleId);
        if (title != null) {
            // In the gradient, as every HushGram title is.
            title.setTextColor(this.title);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            title.setSingleLine(false);
            title.setMaxLines(Integer.MAX_VALUE);
        }
        // AlertDialog's own message, and the one a preference's dialog layout brings, which is the
        // one on show there: AlertDialog's own sits GONE above it, and findViewById finds that first.
        if (window != null) paintMessages(window.getDecorView());
        android.widget.ListView choices = dialog.getListView();
        if (choices != null && choices.getAdapter() != null && !(choices.getAdapter() instanceof DialogChoices)) {
            DialogChoices.swap(choices, new DialogChoices(choices.getAdapter(), this));
            choices.setDivider(null);
        }
        if (choices != null) {
            choices.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            choices.setDivider(null);
            choices.setDividerHeight(0);
        }
        stackDialogActions(dialog);
        if (choices != null) DialogContentBounds.limit(choices);
        else {
            int scrollId = dialog.getContext().getResources().getIdentifier("scrollView", "id", "android");
            if (scrollId != 0) DialogContentBounds.limit(dialog.findViewById(scrollId));
        }
        View field = dialog.findViewById(android.R.id.edit);
        if (field instanceof EditText) paintField((EditText) field);
        if (window != null) startTextAtTheStart(window.getDecorView());
        if (window != null) followFont(window.getDecorView());
    }

    /** Dialog windows already following the picked font, so a repaint doesn't watch one twice. */
    private static final Set<View> FONT_WATCHED = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<>()));

    /**
     * With the font patch in the build, a dialog's text follows the font picked for Instagram's,
     * as the settings page's does (#166). The "i" descriptions, pickers and prompts are windows of
     * their own, which the page's watcher never sees.
     */
    private static void followFont(View decor) {
        if (!PatchFamily.FONT.inBuild() || !FONT_WATCHED.add(decor)) return;
        decor.getViewTreeObserver().addOnPreDrawListener(new SettingsDialog.FontDraw(decor));
    }

    /**
     * Text set to start at its start edge starts at the layout's: on the right in a right-to-left
     * layout, under the title, where HushGram's English otherwise sits flush left. Centred text and
     * buttons keep their gravity, a field keeps the direction of what's typed, and a list's rows
     * are its adapter's.
     */
    public static void startTextAtTheStart(View view) {
        if (view instanceof android.widget.AdapterView) return;
        if (view instanceof TextView && !(view instanceof EditText)) {
            TextView text = (TextView) view;
            if ((text.getGravity() & android.view.Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK) == android.view.Gravity.START
                    && text.getTextAlignment() == View.TEXT_ALIGNMENT_GRAVITY) {
                text.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) startTextAtTheStart(group.getChildAt(index));
        }
    }

    /** Reuse the framework buttons to preserve listeners, enabled states and dismissal. */
    private void stackDialogActions(AlertDialog dialog) {
        int panelId = dialog.getContext().getResources().getIdentifier("buttonPanel", "id", "android");
        View panel = panelId == 0 ? null : dialog.findViewById(panelId);
        if (!(panel instanceof ViewGroup)) return;
        ViewGroup host = (ViewGroup) panel;
        LinearLayout column = new LinearLayout(dialog.getContext());
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(host, 20), dp(host, 8), dp(host, 20), dp(host, 16));
        for (int which : new int[]{AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEUTRAL, AlertDialog.BUTTON_NEGATIVE}) {
            Button button = dialog.getButton(which);
            if (button == null || button.getVisibility() == View.GONE) continue;
            if (button.getParent() instanceof ViewGroup) ((ViewGroup) button.getParent()).removeView(button);
            paintAction(button, which == AlertDialog.BUTTON_POSITIVE);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            size.topMargin = column.getChildCount() == 0 ? 0 : dp(host, 8);
            column.addView(button, size);
        }
        host.removeAllViews();
        host.setPadding(0, 0, 0, 0);
        if (host instanceof LinearLayout) ((LinearLayout) host).setOrientation(LinearLayout.VERTICAL);
        host.addView(column, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /**
     * A dialog's text field. The framework theme draws its underline, cursor and selection in
     * the framework's teal, so they take the accent the buttons have.
     */
    void paintField(EditText field) {
        field.setHintTextColor(dimmedWhenDisabled(hint));
        GradientDrawable outline = new GradientDrawable();
        outline.setColor(iconSurface);
        outline.setStroke(dp(field, 2), interactionOutline(Color.TRANSPARENT));
        outline.setCornerRadius(dp(field, 12));
        field.setBackgroundTintList(null);
        field.setBackground(outline);
        field.setPaddingRelative(dp(field, 12), dp(field, 10), dp(field, 12), dp(field, 10));
        field.setTextColor(dimmedWhenDisabled(title));
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        field.setMinHeight(dp(field, 48));
        field.setHighlightColor(half(accent));
        // Android 9 has no setters for the cursor and handles, so they keep the framework's colour.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        Drawable cursor = field.getTextCursorDrawable();
        if (cursor != null) {
            cursor = cursor.mutate();
            cursor.setTint(accent);
            field.setTextCursorDrawable(cursor);
        }
        Drawable handle = field.getTextSelectHandle();
        if (handle != null) {
            handle = handle.mutate();
            handle.setTint(accent);
            field.setTextSelectHandle(handle);
        }
        Drawable left = field.getTextSelectHandleLeft();
        if (left != null) {
            left = left.mutate();
            left.setTint(accent);
            field.setTextSelectHandleLeft(left);
        }
        Drawable right = field.getTextSelectHandleRight();
        if (right != null) {
            right = right.mutate();
            right.setTint(accent);
            field.setTextSelectHandleRight(right);
        }
    }

    private void paintMessages(View view) {
        if (view instanceof TextView && view.getId() == android.R.id.message) {
            TextView message = (TextView) view;
            message.setTextColor(dimmedWhenDisabled(summary));
            message.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            message.setLineSpacing(dp(view, 2), 1);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) paintMessages(group.getChildAt(index));
        }
    }

    /** Paints a row with the colours on show, if there are any. */
    static void row(View row, Preference preference) {
        ScreenColors used = current();
        used.paintRow(row, preference);
        CharSequence description = AnimatedSettingsSwitch.summary(preference);
        TextView summary = row.findViewById(android.R.id.summary);
        if (summary != null && preference.getSummary() != null) {
            summary.setText(description);
            if (android.text.TextUtils.isEmpty(description)) summary.setVisibility(View.GONE);
        }
        DescriptionInfo.bind(row, preference.isEnabled() && preference.isSelectable() ? description : null);
        NewRowDots.paint(row, preference, used.accent);
        // After paintRow, whose icon tint would turn the red "!" the heading's colour.
        MetaSees.paint(row, preference, used);
    }

    /** Paints a section title with the colours on show, if there are any. */
    static void heading(View row) {
        current().paintHeading(row);
    }

    /** Paints both recovery actions even if the ordinary settings page failed to initialize. */
    static void recoveryAction(View row, boolean primary) {
        ScreenColors colors = forScreen(row.getContext());
        (colors == null ? current() : colors).paintRecoveryAction(row, primary);
    }

    /** Paints a dialog with the colours on show, if there are any. */
    public static void dialog(@Nullable AlertDialog dialog) {
        if (dialog != null) forScreen(dialog.getContext()).paint(dialog);
    }

    /** Styles a runtime dialog's own input without changing its validation or input type. */
    public static void styleField(EditText field) {
        forScreen(field.getContext()).paintField(field);
    }

    /** Searches use a tonal field without the form-input outline. */
    public static void styleSearchField(EditText field) {
        styleField(field);
        if (field.getBackground() instanceof GradientDrawable) {
            GradientDrawable surface = (GradientDrawable) field.getBackground();
            surface.setColor(forScreen(field.getContext()).card);
            surface.setStroke(0, Color.TRANSPARENT);
        }
    }

    /** Styles an existing action without replacing its content, listeners or accessibility delegate. */
    public static void styleAction(TextView action, boolean primary) {
        forScreen(action.getContext()).paintAction(action, primary);
    }

    void paintAction(TextView action, boolean primary) {
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(dimmedWhenDisabled(primary ? accent : card));
        surface.setStroke(dp(action, 2), interactionOutline(Color.TRANSPARENT, primary ? onAccent : heading));
        surface.setCornerRadius(dp(action, 12));
        action.setBackgroundTintList(null);
        // View's tint pass mutates the background after setting its state. Mutate first so
        // that pass cannot replace enabled children with fresh, empty-state copies.
        action.setBackground(boundedRipple(
                interactionRipple(primary ? onAccent : heading), surface,
                surface.getConstantState().newDrawable().mutate()).mutate());
        action.setTextColor(dimmedWhenDisabled(primary ? onAccent : secondaryActionText()));
        action.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        action.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        action.setAllCaps(false);
        action.setSingleLine(false);
        action.setMaxLines(Integer.MAX_VALUE);
        action.setEllipsize(null);
        action.setHorizontallyScrolling(false);
        action.setGravity(android.view.Gravity.CENTER);
        action.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        action.setMinHeight(dp(action, 48));
        action.setMinimumHeight(dp(action, 48));
        action.setMinWidth(dp(action, 64));
        action.setMinimumWidth(dp(action, 64));
        action.setPaddingRelative(dp(action, 16), dp(action, 12), dp(action, 16), dp(action, 12));
    }

    /** Compact actions retain the shared interaction states without becoming filled buttons. */
    public static void styleIconAction(View action) {
        ScreenColors colors = forScreen(action.getContext());
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(Color.TRANSPARENT);
        surface.setCornerRadius(dp(action, 8));
        surface.setStroke(dp(action, 2), colors.interactionOutline(Color.TRANSPARENT));
        action.setBackgroundTintList(null);
        action.setBackground(boundedRipple(interactionRipple(colors.heading), surface, null).mutate());
    }

    private static int dp(View view, int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                view.getResources().getDisplayMetrics()));
    }

    /** A switch's track: the thumb's colour at half strength, as Material's own switch draws it. */
    public static int half(int color) {
        return (color & 0x00FFFFFF) | 0x80000000;
    }

    static void settingsClosed() { SETTINGS_SCREENS.updateAndGet(open -> Math.max(0, open - 1)); }
    static void settingsClosedForTests() { SETTINGS_SCREENS.set(0); }
}

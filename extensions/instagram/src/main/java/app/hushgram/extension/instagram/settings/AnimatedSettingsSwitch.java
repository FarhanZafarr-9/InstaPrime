/* Copyright 2026 InstaPrime contributors. Based on https://github.com/SysAdminDoc/HushGram */
package app.hushgram.extension.instagram.settings;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.view.View;
import android.widget.Switch;

/** Keeps preference rebinding from snapping the visible switch to its destination. */
final class AnimatedSettingsSwitch extends Switch {
    private Motion motion;
    private ScreenColors colors;
    private SwitchThumb thumb;
    private Integer accentOverride;
    private boolean restartPending;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    AnimatedSettingsSwitch(Context context) {
        super(context);
        setShowText(false);
        setBackground(null);
        setColors(ScreenColors.current());
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    void setColors(ScreenColors palette) {
        if (colors == palette) return;
        colors = palette;
        thumb = new SwitchThumb(getContext(), palette);
        thumb.setRestartPending(restartPending);
        thumb.setAccent(accentOverride);
        setThumbDrawable(new InsetDrawable(thumb, 0, dp(6), 0, dp(6)));
        GradientDrawable track = new GradientDrawable() {
            @Override public boolean getPadding(Rect out) { out.set(dp(6), dp(6), dp(6), dp(6)); return true; }
        };
        track.setSize(dp(52), dp(32));
        setTrackDrawable(track);
        setSwitchMinWidth(dp(52));
        setThumbTextPadding(0);
        invalidate();
    }

    /** Owned by the preference, so replacing/recycling its view does not lose the transition. */
    static final class Motion {
        float progress;
        boolean initialized;
        boolean checked;
        ValueAnimator transition;
        private java.lang.ref.WeakReference<AnimatedSettingsSwitch> host = new java.lang.ref.WeakReference<>(null);

        void bind(AnimatedSettingsSwitch view) {
            host = new java.lang.ref.WeakReference<>(view);
            update(view.isChecked());
        }

        void update(boolean next) {
            if (initialized && checked == next) return;
            if (transition != null) transition.cancel();
            checked = next;
            float target = next ? 1f : 0f;
            if (!initialized || !ValueAnimator.areAnimatorsEnabled()) {
                progress = target;
            } else {
                transition = ValueAnimator.ofFloat(progress, target);
                transition.setDuration(220);
                transition.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
                transition.addUpdateListener(frame -> {
                    progress = (float) frame.getAnimatedValue();
                    AnimatedSettingsSwitch view = host.get();
                    if (view != null) view.invalidate();
                });
                transition.start();
            }
            initialized = true;
        }
    }

    void unbindMotion() { motion = null; }

    /** A danger row draws its on track in the danger accent instead of the page accent. */
    void setAccent(Integer accent) {
        if (accent == null ? accentOverride == null : accent.equals(accentOverride)) return;
        accentOverride = accent;
        if (thumb != null) thumb.setAccent(accent);
        invalidate();
    }

    int activeAccent() {
        return accentOverride != null ? accentOverride : colors.accent;
    }

    void setRestartPending(boolean pending) {
        restartPending = pending;
        thumb.setRestartPending(pending);
        invalidate();
    }

    boolean restartPending() { return restartPending; }

    /** UI-only shortening keeps the original strings available to search and translations. */
    static CharSequence summary(android.preference.Preference row) {
        CharSequence text = row.getSummary();
        app.hushgram.extension.shared.settings.Setting<?> setting =
                app.hushgram.extension.shared.settings.Setting.getSettingFromPath(row.getKey());
        if (setting == null || !setting.rebootApp || text == null) return text;
        return compact(text.toString());
    }

    static String compact(String description) {
        // Only application instructions; "until you restart" and other behavior stays intact.
        String[] instructions = {"Restart Instagram to see the change.", "Restart Instagram to see a change.",
                "Restart Instagram to see the change on Home.", "Restart Instagram to see it.",
                "Restart Instagram to see them.", "Restart Instagram to apply these choices.",
                "Instagram needs a restart to use it.",
                "Restart Instagram after changing it.", "Restart Instagram after a change.",
                "It shows from the next start.", "Shows from the next start.", "Needs a restart.", "Takes a restart."};
        String text = description;
        for (String instruction : instructions) {
            text = text.replace(instruction, "");
            String translated = app.hushgram.extension.shared.L10n.t(instruction);
            if (!instruction.equals(translated)) text = text.replace(translated, "");
        }
        return text.replaceAll(" {2,}", " ").trim();
    }

    static boolean pending(android.preference.Preference row) {
        return app.hushgram.extension.shared.settings.preference.AbstractPreferenceFragment.restartPending.contains(row.getKey());
    }

    void bindMotion(Motion value) {
        motion = value;
        value.bind(this);
        invalidate();
    }

    @Override public void setChecked(boolean checked) {
        super.setChecked(checked);
        if (motion != null) motion.update(checked);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (colors == null) return;
        if (colors.flat) {
            super.onDraw(canvas);
            return;
        }
        float progress = motion == null ? (isChecked() ? 1f : 0f) : motion.progress;
        float left = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? getPaddingLeft()
                : getWidth() - getPaddingRight() - dp(52);
        float top = (getHeight() - dp(32)) / 2f;
        paint.setColor(isEnabled() ? blend(colors.switchOff, activeAccent(), progress) : colors.switchOff);
        paint.setAlpha(255);
        canvas.drawRoundRect(left, top, left + dp(52), top + dp(32), dp(16), dp(16), paint);
        float slide = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? 1f - progress : progress;
        int x = Math.round(left + dp(6) + dp(20) * slide);
        thumb.setBounds(x, Math.round(top) + dp(6), x + dp(20), Math.round(top) + dp(26));
        thumb.setVisualProgress(progress);
        thumb.draw(canvas);
    }

    private static int blend(int from, int to, float p) {
        return Color.rgb(Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * p),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * p),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * p));
    }
}

package app.nuvio.extension;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;

/**
 * Displays a floating Filter pill button in the top bar on Nuvio's
 * StreamsScreen, without modifying Compose compiler output.
 */
@SuppressWarnings("unused")
public final class StreamFilterOverlay {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static WeakReference<Activity> activityRef = new WeakReference<>(null);
    private static WeakReference<TextView> pillRef = new WeakReference<>(null);
    private static volatile boolean visible = false;

    private StreamFilterOverlay() {
    }

    public static void attach(final Activity activity) {
        if (activity == null) {
            return;
        }
        StreamFilterHelper.loadPrefs(activity);
        activityRef = new WeakReference<>(activity);
        pillRef = new WeakReference<>(null);
    }

    public static void detach(final Activity activity) {
        Activity current = activityRef.get();
        if (current == activity) {
            removePill(current);
            activityRef = new WeakReference<>(null);
            pillRef = new WeakReference<>(null);
            visible = false;
        }
    }

    public static void onStreamListVisible() {
        visible = true;
        MAIN.post(StreamFilterOverlay::syncVisibility);
    }

    public static void onStreamListHidden() {
        visible = false;
        MAIN.post(StreamFilterOverlay::syncVisibility);
    }

    public static void onRouteChanged(boolean isStreamRoute) {
        if (!isStreamRoute && visible) {
            visible = false;
            MAIN.post(StreamFilterOverlay::syncVisibility);
        }
    }

    public static void refreshPillLabel() {
        MAIN.post(() -> {
            TextView pill = pillRef.get();
            Activity activity = activityRef.get();
            if (pill != null && activity != null) {
                stylePill(activity, pill);
            }
        });
    }

    private static void syncVisibility() {
        final Activity activity = activityRef.get();
        if (activity == null || activity.isFinishing()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1 && activity.isDestroyed()) {
            return;
        }

        TextView pill = pillRef.get();
        if (!visible) {
            if (pill != null) {
                pill.setVisibility(View.GONE);
            }
            return;
        }

        if (pill == null) {
            pill = createAndAttachPill(activity);
            if (pill == null) {
                return;
            }
            pillRef = new WeakReference<>(pill);
        }
        stylePill(activity, pill);
        updateTopMargin(activity, pill);
        pill.setVisibility(View.VISIBLE);
        pill.bringToFront();
    }

    private static TextView createAndAttachPill(final Activity activity) {
        View decor = activity.getWindow().getDecorView();
        if (!(decor instanceof ViewGroup)) {
            return null;
        }
        ViewGroup content = (ViewGroup) decor;

        final TextView pill = new TextView(activity);
        pill.setGravity(Gravity.CENTER);
        pill.setSingleLine(true);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        int hPad = dp(activity, 14);
        pill.setPadding(hPad, 0, hPad, 0);
        pill.setClickable(true);
        pill.setFocusable(true);
        pill.setElevation(dp(activity, 6));
        pill.setContentDescription("Filter streams");
        pill.setOnClickListener(v -> StreamFilterHelper.showFilterDialog(activity));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(activity, 34),
                Gravity.TOP | Gravity.RIGHT
        );
        lp.rightMargin = dp(activity, 16);
        lp.topMargin = dp(activity, 11);
        content.addView(pill, lp);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            pill.setOnApplyWindowInsetsListener((v, insets) -> {
                updateTopMargin(activity, v);
                return insets;
            });
        }
        pill.post(() -> updateTopMargin(activity, pill));
        return pill;
    }

    private static void stylePill(Activity activity, TextView pill) {
        boolean active = StreamFilterHelper.hasActiveFilter();
        pill.setText(StreamFilterHelper.getBadgeText());
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(activity, 17));
        if (active) {
            bg.setColor(Color.parseColor("#E6F2F4F8"));
            bg.setStroke(dp(activity, 1), Color.parseColor("#FFFFFFFF"));
            pill.setTextColor(Color.parseColor("#0D1016"));
        } else {
            bg.setColor(Color.parseColor("#8C0E1117"));
            bg.setStroke(dp(activity, 1), Color.parseColor("#38FFFFFF"));
            pill.setTextColor(Color.parseColor("#F5F7FA"));
        }
        pill.setBackground(bg);
    }

    private static void updateTopMargin(Activity activity, View pill) {
        ViewGroup.LayoutParams rawLp = pill.getLayoutParams();
        if (!(rawLp instanceof FrameLayout.LayoutParams)) {
            return;
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) rawLp;
        int topInset = 0;
        View decor = activity.getWindow() != null ? activity.getWindow().getDecorView() : null;
        if (decor != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            WindowInsets insets = decor.getRootWindowInsets();
            if (insets != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    topInset = insets.getInsets(
                            WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()
                    ).top;
                } else {
                    topInset = insets.getSystemWindowInsetTop();
                }
            }
        }
        if (topInset == 0) {
            int resId = activity.getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (resId > 0) {
                topInset = activity.getResources().getDimensionPixelSize(resId);
            }
        }
        // Margins are relative to the parent. Convert the desired screen Y
        // coordinate to that space so the status bar is only counted once.
        View parent = pill.getParent() instanceof View ? (View) pill.getParent() : null;
        if (parent == null || !parent.isLaidOut()) {
            return;
        }
        int[] parentPosition = new int[2];
        parent.getLocationOnScreen(parentPosition);
        int newTop = Math.max(0, topInset + dp(activity, 11)
                - parentPosition[1] - parent.getPaddingTop());
        if (lp.topMargin != newTop) {
            lp.topMargin = newTop;
            pill.setLayoutParams(lp);
        }
    }

    private static void removePill(Activity activity) {
        TextView pill = pillRef.get();
        if (pill == null) {
            return;
        }
        ViewGroup parent = (ViewGroup) pill.getParent();
        if (parent != null) {
            parent.removeView(pill);
        }
    }

    private static int dp(Activity activity, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                activity.getResources().getDisplayMetrics()
        ));
    }
}

package app.nuvio.extension;

import android.app.Activity;
import java.lang.ref.WeakReference;

/** Keeps the activity available to the source-row filter action. */
public final class StreamFilterOverlay {
    private static WeakReference<Activity> activityRef = new WeakReference<>(null);

    private StreamFilterOverlay() {}

    public static void attach(Activity activity) {
        if (activity == null) return;
        StreamFilterHelper.loadPrefs(activity);
        activityRef = new WeakReference<>(activity);
    }

    public static void detach(Activity activity) {
        if (activityRef.get() == activity) activityRef.clear();
    }

    public static void showFilter() {
        Activity activity = activityRef.get();
        if (activity != null && !activity.isFinishing()) {
            activity.runOnUiThread(() -> StreamFilterHelper.showFilterDialog(activity));
        }
    }

    public static void refreshPillLabel() {
        // The source-row icon has no text to refresh.
    }
}

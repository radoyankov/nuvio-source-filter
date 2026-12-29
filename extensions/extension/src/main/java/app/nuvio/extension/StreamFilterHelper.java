package app.nuvio.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@SuppressWarnings("unused")
public final class StreamFilterHelper {

    private static final String PREFS_NAME = "morphe_nuvio_stream_filter";
    private static final String KEY_RESOLUTION = "resolution";
    private static final String KEY_MAX_SIZE = "max_size";
    private static final String KEY_HDR = "hdr";
    private static final String KEY_CACHED_ONLY = "cached_only";
    private static final String KEY_KEYWORD = "keyword";

    private static final Pattern SIZE_PATTERN = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*(tb|gb|mb)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern RES_4K = Pattern.compile("(?i)(?:^|[^a-z0-9])(2160p|4k|uhd)(?:[^a-z0-9]|$)");
    private static final Pattern RES_1080 = Pattern.compile("(?i)(?:^|[^a-z0-9])(1080p|1080i|fhd)(?:[^a-z0-9]|$)");
    private static final Pattern RES_720 = Pattern.compile("(?i)(?:^|[^a-z0-9])(720p|720i)(?:[^a-z0-9]|$)");
    private static final Pattern RES_480 = Pattern.compile("(?i)(?:^|[^a-z0-9])(480p|576p|360p|dvdrip|sd)(?:[^a-z0-9]|$)");
    private static final Pattern HDR_PATTERN = Pattern.compile(
            "(?i)(?:^|[^a-z0-9])(hdr10\\+?|hdr|dolby[ ._-]?vision|dovi|dv|hlg)(?:[^a-z0-9]|$)"
    );

    public enum Resolution {
        ALL("All"),
        UHD_4K("4K / 2160p"),
        FHD_1080P("1080p"),
        HD_720P("720p"),
        SD_480P("480p / SD");

        final String label;

        Resolution(String label) {
            this.label = label;
        }
    }

    public enum MaxSize {
        UNLIMITED("Any Size", Long.MAX_VALUE),
        UNDER_2GB("≤ 2 GB", 2L * 1024 * 1024 * 1024),
        UNDER_5GB("≤ 5 GB", 5L * 1024 * 1024 * 1024),
        UNDER_10GB("≤ 10 GB", 10L * 1024 * 1024 * 1024),
        UNDER_15GB("≤ 15 GB", 15L * 1024 * 1024 * 1024),
        UNDER_30GB("≤ 30 GB", 30L * 1024 * 1024 * 1024),
        UNDER_50GB("≤ 50 GB", 50L * 1024 * 1024 * 1024);

        final String label;
        final long maxBytes;

        MaxSize(String label, long maxBytes) {
            this.label = label;
            this.maxBytes = maxBytes;
        }
    }

    public enum HdrMode {
        ANY("Any"),
        HDR_ONLY("HDR / DV"),
        SDR_ONLY("SDR Only");

        final String label;

        HdrMode(String label) {
            this.label = label;
        }
    }

    private static volatile boolean prefsLoaded = false;
    private static volatile Resolution selectedResolution = Resolution.ALL;
    private static volatile MaxSize selectedMaxSize = MaxSize.UNLIMITED;
    private static volatile HdrMode selectedHdr = HdrMode.ANY;
    private static volatile boolean cachedOnly = false;
    private static volatile String keyword = "";

    private static volatile int lastTotalCount = -1;
    private static volatile int lastKeptCount = -1;

    private static volatile StreamRepoBridge repoBridge;

    private StreamFilterHelper() {
    }

    public static void setRepository(Object repo) {
        if (repo instanceof StreamRepoBridge) {
            repoBridge = (StreamRepoBridge) repo;
        }
    }

    public static void loadPrefs(Context context) {
        if (prefsLoaded || context == null) {
            return;
        }
        synchronized (StreamFilterHelper.class) {
            if (prefsLoaded) {
                return;
            }
            SharedPreferences prefs = context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            selectedResolution = enumOrDefault(Resolution.values(), prefs.getString(KEY_RESOLUTION, null), Resolution.ALL);
            selectedMaxSize = enumOrDefault(MaxSize.values(), prefs.getString(KEY_MAX_SIZE, null), MaxSize.UNLIMITED);
            selectedHdr = enumOrDefault(HdrMode.values(), prefs.getString(KEY_HDR, null), HdrMode.ANY);
            cachedOnly = prefs.getBoolean(KEY_CACHED_ONLY, false);
            String savedKeyword = prefs.getString(KEY_KEYWORD, "");
            keyword = savedKeyword == null ? "" : savedKeyword.trim();
            prefsLoaded = true;
        }
    }

    private static void savePrefs(Context context) {
        if (context == null) {
            return;
        }
        context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_RESOLUTION, selectedResolution.name())
                .putString(KEY_MAX_SIZE, selectedMaxSize.name())
                .putString(KEY_HDR, selectedHdr.name())
                .putBoolean(KEY_CACHED_ONLY, cachedOnly)
                .putString(KEY_KEYWORD, keyword)
                .apply();
    }

    private static <E extends Enum<E>> E enumOrDefault(E[] values, String name, E fallback) {
        if (name == null) {
            return fallback;
        }
        for (E v : values) {
            if (v.name().equals(name)) {
                return v;
            }
        }
        return fallback;
    }

    public static boolean hasActiveFilter() {
        return selectedResolution != Resolution.ALL
                || selectedMaxSize != MaxSize.UNLIMITED
                || selectedHdr != HdrMode.ANY
                || cachedOnly
                || (keyword != null && !keyword.isEmpty());
    }

    public static int activeFilterCount() {
        int count = 0;
        if (selectedResolution != Resolution.ALL) count++;
        if (selectedMaxSize != MaxSize.UNLIMITED) count++;
        if (selectedHdr != HdrMode.ANY) count++;
        if (cachedOnly) count++;
        if (keyword != null && !keyword.isEmpty()) count++;
        return count;
    }

    public static String getBadgeText() {
        int active = activeFilterCount();
        if (active == 0) {
            return "Filter";
        }
        StringBuilder sb = new StringBuilder();
        if (selectedResolution != Resolution.ALL) {
            switch (selectedResolution) {
                case UHD_4K:
                    sb.append("4K");
                    break;
                case FHD_1080P:
                    sb.append("1080p");
                    break;
                case HD_720P:
                    sb.append("720p");
                    break;
                case SD_480P:
                    sb.append("480p");
                    break;
                default:
                    break;
            }
        }
        if (selectedMaxSize != MaxSize.UNLIMITED) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(selectedMaxSize.label);
        }
        if (sb.length() == 0) {
            sb.append("Filter (").append(active).append(")");
        } else if (active > (selectedResolution != Resolution.ALL ? 1 : 0) + (selectedMaxSize != MaxSize.UNLIMITED ? 1 : 0)) {
            sb.append(" +").append(active - (selectedResolution != Resolution.ALL ? 1 : 0) - (selectedMaxSize != MaxSize.UNLIMITED ? 1 : 0));
        }
        if (lastTotalCount >= 0 && lastKeptCount >= 0) {
            sb.append(" (").append(lastKeptCount).append("/").append(lastTotalCount).append(")");
        }
        return sb.toString();
    }

    /**
     * Called from StreamsUiState.filteredGroups(). Returns the original list untouched when no filter is active.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static List filterGroups(List groups) {
        if (groups == null || groups.isEmpty()) {
            updateCounts(-1, -1);
            return groups;
        }
        if (!hasActiveFilter()) {
            int total = countTotalStreams(groups);
            updateCounts(total, total);
            return groups;
        }

        int total = 0;
        int keptTotal = 0;
        List<Object> result = new ArrayList<>(groups.size());

        for (Object groupObj : groups) {
            if (!(groupObj instanceof StreamGroupBridge)) {
                result.add(groupObj);
                continue;
            }
            StreamGroupBridge group = (StreamGroupBridge) groupObj;
            List<?> streams = group.patch_getStreams();
            if (streams == null || streams.isEmpty()) {
                result.add(groupObj);
                continue;
            }

            List<Object> kept = new ArrayList<>(streams.size());
            for (Object itemObj : streams) {
                total++;
                if (!(itemObj instanceof StreamItemBridge)) {
                    kept.add(itemObj);
                    keptTotal++;
                    continue;
                }
                if (matchesFilter((StreamItemBridge) itemObj)) {
                    kept.add(itemObj);
                    keptTotal++;
                }
            }

            if (kept.size() == streams.size()) {
                result.add(groupObj);
            } else {
                result.add(group.patch_withStreams(kept));
            }
        }

        updateCounts(total, keptTotal);
        return result;
    }

    private static int countTotalStreams(List<?> groups) {
        int total = 0;
        for (Object groupObj : groups) {
            if (groupObj instanceof StreamGroupBridge) {
                List<?> streams = ((StreamGroupBridge) groupObj).patch_getStreams();
                if (streams != null) {
                    total += streams.size();
                }
            }
        }
        return total;
    }

    private static void updateCounts(int total, int kept) {
        if (total != lastTotalCount || kept != lastKeptCount) {
            lastTotalCount = total;
            lastKeptCount = kept;
            StreamFilterOverlay.refreshPillLabel();
        }
    }

    public static boolean matchesFilter(StreamItemBridge item) {
        String text = item.patch_getSearchText();
        if (text == null) {
            text = "";
        }

        if (selectedResolution != Resolution.ALL) {
            switch (selectedResolution) {
                case UHD_4K:
                    if (!RES_4K.matcher(text).find()) return false;
                    break;
                case FHD_1080P:
                    if (!RES_1080.matcher(text).find()) return false;
                    break;
                case HD_720P:
                    if (!RES_720.matcher(text).find()) return false;
                    break;
                case SD_480P:
                    if (!RES_480.matcher(text).find()) return false;
                    break;
                default:
                    break;
            }
        }

        if (selectedMaxSize != MaxSize.UNLIMITED) {
            long bytes = item.patch_getSizeBytes();
            if (bytes <= 0L) {
                bytes = parseSizeFromText(text);
            }
            if (bytes > 0L && bytes > selectedMaxSize.maxBytes) {
                return false;
            }
        }

        if (selectedHdr != HdrMode.ANY) {
            boolean isHdr = HDR_PATTERN.matcher(text).find();
            if (selectedHdr == HdrMode.HDR_ONLY && !isHdr) return false;
            if (selectedHdr == HdrMode.SDR_ONLY && isHdr) return false;
        }

        if (cachedOnly && !item.patch_isCachedDebrid()) {
            return false;
        }

        String kw = keyword;
        if (kw != null && !kw.isEmpty()) {
            String lower = text.toLowerCase(Locale.ROOT);
            for (String token : kw.toLowerCase(Locale.ROOT).split("\\s+")) {
                if (!token.isEmpty() && !lower.contains(token)) {
                    return false;
                }
            }
        }

        return true;
    }

    private static long parseSizeFromText(String text) {
        Matcher m = SIZE_PATTERN.matcher(text);
        long largest = -1L;
        while (m.find()) {
            String numStr = m.group(1);
            String unit = m.group(2);
            if (numStr == null || unit == null) continue;
            try {
                double val = Double.parseDouble(numStr.replace(',', '.'));
                long bytes;
                String u = unit.toLowerCase(Locale.ROOT);
                if ("tb".equals(u)) {
                    bytes = (long) (val * 1024d * 1024d * 1024d * 1024d);
                } else if ("gb".equals(u)) {
                    bytes = (long) (val * 1024d * 1024d * 1024d);
                } else {
                    bytes = (long) (val * 1024d * 1024d);
                }
                if (bytes > largest) {
                    largest = bytes;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return largest;
    }

    public static void showFilterDialog(final Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        loadPrefs(activity);

        final Resolution[] draftRes = {selectedResolution};
        final MaxSize[] draftSize = {selectedMaxSize};
        final HdrMode[] draftHdr = {selectedHdr};
        final boolean[] draftCached = {cachedOnly};

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 20);
        root.setPadding(pad, dp(activity, 14), pad, dp(activity, 10));
        root.setBackgroundColor(Color.parseColor("#14171D"));

        // Resolution section
        root.addView(sectionLabel(activity, "Resolution"));
        final Button[] resButtons = new Button[Resolution.values().length];
        root.addView(buildChipRow(activity, Resolution.values(), draftRes[0], resButtons,
                r -> {
                    draftRes[0] = r;
                    styleChipSelection(resButtons, Resolution.values(), draftRes[0]);
                }));

        // Max file size section
        root.addView(sectionLabel(activity, "Max File Size"));
        final Button[] sizeButtons = new Button[MaxSize.values().length];
        LinearLayout sizeRow1 = new LinearLayout(activity);
        sizeRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout sizeRow2 = new LinearLayout(activity);
        sizeRow2.setOrientation(LinearLayout.HORIZONTAL);
        MaxSize[] allSizes = MaxSize.values();
        for (int i = 0; i < allSizes.length; i++) {
            final MaxSize s = allSizes[i];
            Button btn = chipButton(activity, s.label);
            sizeButtons[i] = btn;
            btn.setOnClickListener(v -> {
                draftSize[0] = s;
                styleChipSelection(sizeButtons, allSizes, draftSize[0]);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 34));
            lp.setMargins(0, 0, dp(activity, 6), dp(activity, 6));
            btn.setLayoutParams(lp);
            (i < 4 ? sizeRow1 : sizeRow2).addView(btn);
        }
        styleChipSelection(sizeButtons, allSizes, draftSize[0]);
        root.addView(sizeRow1);
        root.addView(sizeRow2);

        // HDR section
        root.addView(sectionLabel(activity, "Dynamic Range"));
        final Button[] hdrButtons = new Button[HdrMode.values().length];
        root.addView(buildChipRow(activity, HdrMode.values(), draftHdr[0], hdrButtons,
                h -> {
                    draftHdr[0] = h;
                    styleChipSelection(hdrButtons, HdrMode.values(), draftHdr[0]);
                }));

        // Cached debrid toggle
        CheckBox cachedCheck = new CheckBox(activity);
        cachedCheck.setText("Cached debrid streams only");
        cachedCheck.setTextColor(Color.WHITE);
        cachedCheck.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        cachedCheck.setChecked(draftCached[0]);
        LinearLayout.LayoutParams checkLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        checkLp.topMargin = dp(activity, 12);
        cachedCheck.setLayoutParams(checkLp);
        cachedCheck.setOnCheckedChangeListener((buttonView, isChecked) -> draftCached[0] = isChecked);
        root.addView(cachedCheck);

        // Keyword input
        root.addView(sectionLabel(activity, "Keyword (e.g. HEVC, REMUX, ATMOS)"));
        EditText kwInput = new EditText(activity);
        kwInput.setSingleLine(true);
        kwInput.setInputType(InputType.TYPE_CLASS_TEXT);
        kwInput.setHint("Optional words to require");
        kwInput.setHintTextColor(Color.parseColor("#8A92A0"));
        kwInput.setTextColor(Color.WHITE);
        kwInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        kwInput.setText(keyword);
        kwInput.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(Color.parseColor("#222732"));
        inputBg.setCornerRadius(dp(activity, 10));
        inputBg.setStroke(dp(activity, 1), Color.parseColor("#343C4A"));
        kwInput.setBackground(inputBg);
        root.addView(kwInput);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(root);

        AlertDialog dialog = new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Filter Streams")
                .setView(scroll)
                .setPositiveButton("Apply", (d, which) -> {
                    selectedResolution = draftRes[0];
                    selectedMaxSize = draftSize[0];
                    selectedHdr = draftHdr[0];
                    cachedOnly = draftCached[0];
                    keyword = kwInput.getText() == null ? "" : kwInput.getText().toString().trim();
                    savePrefs(activity);
                    triggerRefresh();
                    StreamFilterOverlay.refreshPillLabel();
                    if (hasActiveFilter() && lastTotalCount > 0 && lastKeptCount == 0) {
                        Toast.makeText(activity, "0 of " + lastTotalCount + " streams match filter", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Reset", (d, which) -> {
                    selectedResolution = Resolution.ALL;
                    selectedMaxSize = MaxSize.UNLIMITED;
                    selectedHdr = HdrMode.ANY;
                    cachedOnly = false;
                    keyword = "";
                    savePrefs(activity);
                    triggerRefresh();
                    StreamFilterOverlay.refreshPillLabel();
                    Toast.makeText(activity, "Stream filters reset", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .create();

        dialog.show();
        if (dialog.getWindow() != null) {
            GradientDrawable dialogBg = new GradientDrawable();
            dialogBg.setColor(Color.parseColor("#14171D"));
            dialogBg.setCornerRadius(dp(activity, 18));
            dialogBg.setStroke(dp(activity, 1), Color.parseColor("#2B3240"));
            dialog.getWindow().setBackgroundDrawable(dialogBg);
        }
    }

    private static void triggerRefresh() {
        StreamRepoBridge bridge = repoBridge;
        if (bridge != null) {
            try {
                bridge.patch_refreshStreams();
            } catch (Throwable ignored) {
            }
        }
    }

    private interface OnPick<T> {
        void onPick(T value);
    }

    private static <E extends Enum<E>> LinearLayout buildChipRow(
            Context ctx,
            E[] values,
            E selected,
            Button[] outButtons,
            OnPick<E> onPick
    ) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < values.length; i++) {
            final E val = values[i];
            String label;
            if (val instanceof Resolution) {
                label = ((Resolution) val).label;
            } else if (val instanceof HdrMode) {
                label = ((HdrMode) val).label;
            } else {
                label = val.name();
            }
            Button btn = chipButton(ctx, label);
            outButtons[i] = btn;
            btn.setOnClickListener(v -> onPick.onPick(val));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(ctx, 34));
            lp.setMargins(0, 0, dp(ctx, 6), dp(ctx, 4));
            btn.setLayoutParams(lp);
            row.addView(btn);
        }
        styleChipSelection(outButtons, values, selected);
        return row;
    }

    private static <E extends Enum<E>> void styleChipSelection(Button[] buttons, E[] values, E selected) {
        for (int i = 0; i < values.length; i++) {
            boolean active = values[i] == selected;
            Button btn = buttons[i];
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(btn.getContext(), 17));
            if (active) {
                bg.setColor(Color.parseColor("#E5E9F0"));
                btn.setTextColor(Color.parseColor("#0D1016"));
            } else {
                bg.setColor(Color.parseColor("#222732"));
                bg.setStroke(dp(btn.getContext(), 1), Color.parseColor("#343C4A"));
                btn.setTextColor(Color.parseColor("#D8DEE9"));
            }
            btn.setBackground(bg);
        }
    }

    private static TextView sectionLabel(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#9AA4B2"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(ctx, 12);
        lp.bottomMargin = dp(ctx, 6);
        tv.setLayoutParams(lp);
        return tv;
    }

    private static Button chipButton(Context ctx, String text) {
        Button btn = new Button(ctx);
        btn.setAllCaps(false);
        btn.setText(text);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        int hPad = dp(ctx, 11);
        btn.setPadding(hPad, 0, hPad, 0);
        btn.setGravity(Gravity.CENTER);
        return btn;
    }

    private static int dp(Context ctx, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                ctx.getResources().getDisplayMetrics()
        ));
    }
}

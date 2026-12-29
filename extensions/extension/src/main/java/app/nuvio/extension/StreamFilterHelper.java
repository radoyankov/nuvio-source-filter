package app.nuvio.extension;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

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
                || (keyword != null && !keyword.isEmpty());
    }

    public static int activeFilterCount() {
        int count = 0;
        if (selectedResolution != Resolution.ALL) count++;
        if (selectedMaxSize != MaxSize.UNLIMITED) count++;
        if (selectedHdr != HdrMode.ANY) count++;
        if (keyword != null && !keyword.isEmpty()) count++;
        return count;
    }

    public static String getBadgeText() {
        int active = activeFilterCount();
        if (active == 0) {
            return "Filter";
        }
        return "Filter(" + active + ")";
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

    private static void applyChanges(Context context) {
        savePrefs(context);
        triggerRefresh();
        StreamFilterOverlay.refreshPillLabel();
    }

    public static void showFilterDialog(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        loadPrefs(activity);

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);

        LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(StreamFilterCompose.sheetColor());
        surface.setCornerRadius(dp(activity, 28));
        surface.setStroke(dp(activity, 1), 0xff252a2a);
        sheet.setBackground(surface);
        sheet.setClipToOutline(true);

        View handle = new View(activity);
        GradientDrawable handleBg = new GradientDrawable();
        handleBg.setColor(0xff3a4040);
        handleBg.setCornerRadius(dp(activity, 4));
        handle.setBackground(handleBg);
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(dp(activity, 36), dp(activity, 4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.setMargins(0, dp(activity, 10), 0, dp(activity, 4));
        sheet.addView(handle, handleParams);

        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 16));
        sheet.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(activity);
        title.setText("Filter streams");
        title.setTextColor(0xfff5f7f8);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        body.addView(title);

        body.addView(sectionLabel(activity, "Resolution"));
        final TextView[] resButtons = new TextView[Resolution.values().length];
        body.addView(buildChipRow(activity, Resolution.values(), selectedResolution, resButtons, r -> {
            selectedResolution = r;
            styleChipSelection(resButtons, Resolution.values(), selectedResolution);
            applyChanges(activity);
        }));

        body.addView(sectionLabel(activity, "Maximum file size"));
        final TextView[] sizeButtons = new TextView[MaxSize.values().length];
        body.addView(buildChipRow(activity, MaxSize.values(), selectedMaxSize, sizeButtons, size -> {
            selectedMaxSize = size;
            styleChipSelection(sizeButtons, MaxSize.values(), selectedMaxSize);
            applyChanges(activity);
        }));

        body.addView(sectionLabel(activity, "HDR"));
        final TextView[] hdrButtons = new TextView[HdrMode.values().length];
        body.addView(buildChipRow(activity, HdrMode.values(), selectedHdr, hdrButtons, hdr -> {
            selectedHdr = hdr;
            styleChipSelection(hdrButtons, HdrMode.values(), selectedHdr);
            applyChanges(activity);
        }));

        body.addView(sectionLabel(activity, "Keywords"));
        EditText kwInput = new EditText(activity);
        kwInput.setSingleLine(true);
        kwInput.setInputType(InputType.TYPE_CLASS_TEXT);
        kwInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        kwInput.setHint("e.g. HEVC, REMUX, ATMOS");
        kwInput.setHintTextColor(0xff969ca3);
        kwInput.setTextColor(0xfff5f7f8);
        kwInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        kwInput.setText(keyword);
        kwInput.setSelection(kwInput.getText().length());
        kwInput.setPadding(dp(activity, 14), dp(activity, 10), dp(activity, 14), dp(activity, 10));
        kwInput.setMinHeight(dp(activity, 48));
        kwInput.setBackground(rounded(activity, StreamFilterCompose.chipColor(), 16));
        kwInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                String next = s == null ? "" : s.toString().trim();
                if (!next.equals(keyword)) {
                    keyword = next;
                    applyChanges(activity);
                }
            }
        });
        body.addView(kwInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View divider = new View(activity);
        divider.setBackgroundColor(0xff252a2a);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 1));
        dividerParams.setMargins(0, dp(activity, 16), 0, dp(activity, 8));
        body.addView(divider, dividerParams);

        LinearLayout actions = new LinearLayout(activity);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        TextView reset = actionText(activity, "Reset", false);
        reset.setOnClickListener(v -> {
            selectedResolution = Resolution.ALL;
            selectedMaxSize = MaxSize.UNLIMITED;
            selectedHdr = HdrMode.ANY;
            kwInput.setText("");
            styleChipSelection(resButtons, Resolution.values(), selectedResolution);
            styleChipSelection(sizeButtons, MaxSize.values(), selectedMaxSize);
            styleChipSelection(hdrButtons, HdrMode.values(), selectedHdr);
            applyChanges(activity);
        });
        TextView done = actionText(activity, "Done", true);
        done.setOnClickListener(v -> dialog.dismiss());
        actions.addView(reset);
        actions.addView(done);
        body.addView(actions);
        kwInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                kwInput.clearFocus();
                return true;
            }
            return false;
        });
        // Avoid opening the keyboard when the sheet first appears.
        body.setFocusableInTouchMode(true);
        body.requestFocus();

        LinearLayout frame = new LinearLayout(activity);
        frame.setPadding(dp(activity, 10), 0, dp(activity, 10), dp(activity, 10));
        frame.addView(sheet, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ScrollView scroll = new ScrollView(activity) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int limit = (int) (getResources().getDisplayMetrics().heightPixels * 0.88f);
                int mode = View.MeasureSpec.getMode(heightSpec);
                int size = View.MeasureSpec.getSize(heightSpec);
                if (mode == View.MeasureSpec.UNSPECIFIED || size > limit) {
                    heightSpec = View.MeasureSpec.makeMeasureSpec(limit, View.MeasureSpec.AT_MOST);
                }
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(frame);
        dialog.setContentView(scroll);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.setWindowAnimations(android.R.style.Animation_InputMethod);
            window.setDimAmount(0.55f);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }
        dialog.show();
        if (window != null) window.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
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

    private static <E extends Enum<E>> FlowLayout buildChipRow(
            Context ctx, E[] values, E selected, TextView[] buttons, OnPick<E> onPick) {
        FlowLayout row = new FlowLayout(ctx);
        for (int i = 0; i < values.length; i++) {
            E value = values[i];
            String label = value instanceof Resolution ? ((Resolution) value).label
                    : value instanceof MaxSize ? ((MaxSize) value).label
                    : value instanceof HdrMode ? ((HdrMode) value).label : value.name();
            TextView chip = chipText(ctx, label);
            buttons[i] = chip;
            chip.setOnClickListener(v -> onPick.onPick(value));
            row.addView(chip);
        }
        styleChipSelection(buttons, values, selected);
        return row;
    }

    private static <E extends Enum<E>> void styleChipSelection(TextView[] buttons, E[] values, E selected) {
        for (int i = 0; i < buttons.length; i++) {
            TextView chip = buttons[i];
            boolean active = values[i] == selected;
            chip.setSelected(active);
            chip.setTextColor(active ? StreamFilterCompose.onAccentColor() : 0xfff5f7f8);
            chip.setBackground(ripple(chip.getContext(),
                    active ? StreamFilterCompose.accentColor() : StreamFilterCompose.chipColor(), 16));
        }
    }

    private static TextView sectionLabel(Context ctx, String text) {
        TextView label = new TextView(ctx);
        label.setText(text);
        label.setTextColor(0xffb8bec5);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(ctx, 16), 0, dp(ctx, 8));
        label.setLayoutParams(params);
        return label;
    }

    private static TextView chipText(Context ctx, String text) {
        TextView chip = new TextView(ctx);
        chip.setText(text);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        chip.setGravity(Gravity.CENTER);
        chip.setMinHeight(dp(ctx, 36));
        chip.setPadding(dp(ctx, 14), dp(ctx, 6), dp(ctx, 14), dp(ctx, 6));
        chip.setFocusable(true);
        return chip;
    }

    private static TextView actionText(Context ctx, String text, boolean primary) {
        TextView view = chipText(ctx, text);
        view.setMinHeight(dp(ctx, 48));
        view.setTextColor(primary ? StreamFilterCompose.onAccentColor() : 0xfff5f7f8);
        view.setBackground(ripple(ctx, primary ? StreamFilterCompose.accentColor() : StreamFilterCompose.chipColor(), 16));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = dp(ctx, 8);
        view.setLayoutParams(params);
        return view;
    }

    private static GradientDrawable rounded(Context ctx, int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(ctx, radius));
        return bg;
    }

    private static RippleDrawable ripple(Context ctx, int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                rounded(ctx, color, radius), null);
    }

    /** Wraps chips to the available width without stretching their labels. */
    private static final class FlowLayout extends ViewGroup {
        private final int gap;

        FlowLayout(Context ctx) {
            super(ctx);
            gap = dp(ctx, 8);
            setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int width = View.MeasureSpec.getSize(widthSpec);
            int x = 0, y = 0, rowHeight = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                child.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
                if (x > 0 && x + w > width) {
                    y += rowHeight + gap;
                    x = 0;
                    rowHeight = 0;
                }
                x += w + gap;
                rowHeight = Math.max(rowHeight, h);
            }
            setMeasuredDimension(resolveSize(width, widthSpec), resolveSize(y + rowHeight, heightSpec));
        }

        @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            int width = right - left, x = 0, y = 0, rowHeight = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
                if (x > 0 && x + w > width) {
                    y += rowHeight + gap;
                    x = 0;
                    rowHeight = 0;
                }
                child.layout(x, y, x + w, y + h);
                x += w + gap;
                rowHeight = Math.max(rowHeight, h);
            }
        }
    }

    private static int dp(Context ctx, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                ctx.getResources().getDisplayMetrics()
        ));
    }
}

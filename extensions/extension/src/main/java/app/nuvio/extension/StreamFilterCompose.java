package app.nuvio.extension;

import android.util.Log;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;

/** Adapts the existing Compose refresh chip to a filter action on beta.12. */
public final class StreamFilterCompose {
    private static Object action;
    private static Object icon;
    private static volatile int sheetColor = 0xff1a1a1a;
    private static volatile int chipColor = 0xff222222;
    private static volatile int accentColor = 0xfff5f5f5;
    private static volatile int onAccentColor = 0xff111111;

    private StreamFilterCompose() {}

    private static final class FilterAction implements InvocationHandler {
        @Override public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            switch (method.getName()) {
                case "invoke":
                    StreamFilterOverlay.showFilter();
                    return Class.forName("asc").getField("a").get(null);
                case "equals": return proxy == args[0];
                case "hashCode": return System.identityHashCode(proxy);
                case "toString": return "Stream filter";
                default: return null;
            }
        }
    }

    public static boolean isFilterAction(Object value) {
        return value != null && Proxy.isProxyClass(value.getClass())
                && Proxy.getInvocationHandler(value) instanceof FilterAction;
    }

    public static synchronized Object getFilterAction(Class<?> actionType) {
        if (action == null || !actionType.isInstance(action)) {
            action = Proxy.newProxyInstance(actionType.getClassLoader(),
                    new Class<?>[] { actionType }, new FilterAction());
        }
        return action;
    }

    public static synchronized Object filterIcon(Object action, Object refreshIcon) {
        if (!isFilterAction(action)) return refreshIcon;
        if (icon != null) return icon;
        try {
            // The supported APK uses these Compose vector classes. Build a funnel
            // in the same 24dp viewport as the existing material icons.
            Class<?> builderType = Class.forName("uc4");
            Class<?> pathType = Class.forName("d30");
            Class<?> brushType = Class.forName("yca");
            Constructor<?> constructor = builderType.getConstructor(String.class,
                    float.class, float.class, float.class, float.class, long.class,
                    int.class, boolean.class, int.class);
            Object builder = constructor.newInstance("StreamFilter", 24f, 24f, 24f, 24f,
                    0L, 0, false, 96);
            Object brush = brushType.getConstructor(long.class).newInstance(-72057594037927936L);
            Object path = Class.forName("lm6").getMethod("f", float.class, float.class)
                    .invoke(null, 3f, 5f);
            Method line = pathType.getMethod("n", float.class, float.class);
            line.invoke(path, 21f, 5f);
            line.invoke(path, 14f, 13f);
            line.invoke(path, 14f, 20f);
            line.invoke(path, 10f, 18f);
            line.invoke(path, 10f, 13f);
            pathType.getMethod("h").invoke(path);
            Field nodes = pathType.getField("a");
            ArrayList<?> list = (ArrayList<?>) nodes.get(path);
            builderType.getMethod("d", builderType, ArrayList.class, int.class, brushType)
                    .invoke(null, builder, list, 0, brush);
            icon = builderType.getMethod("e").invoke(builder);
            return icon;
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.e("StreamFilter", "Could not create source-row filter icon", e);
            return refreshIcon;
        }
    }

    public static String filterDescription(Object action, String refreshDescription) {
        return isFilterAction(action) ? "Filter streams" : refreshDescription;
    }

    // Capture the active Material color scheme while the source chips compose.
    public static void captureTheme(Object scheme) {
        try {
            Object colors = scheme.getClass().getField("a").get(scheme);
            Class<?> type = colors.getClass();
            accentColor = (int) (type.getField("a").getLong(colors) >>> 32);
            onAccentColor = (int) (type.getField("b").getLong(colors) >>> 32);
            sheetColor = (int) (type.getField("p").getLong(colors) >>> 32);
            chipColor = (int) (type.getField("r").getLong(colors) >>> 32);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w("StreamFilter", "Could not read the active Nuvio palette", e);
        }
    }

    static int sheetColor() { return sheetColor; }
    static int chipColor() { return chipColor; }
    static int accentColor() { return accentColor; }
    static int onAccentColor() { return onAccentColor; }
}

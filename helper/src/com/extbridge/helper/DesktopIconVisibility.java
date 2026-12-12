package com.extbridge.helper;

import java.util.HashSet;
import java.util.Set;

/** Private launcher presentation only: never calls PackageManager to disable an app. */
final class DesktopIconVisibility {
    static boolean protectedPackage(String own, String pkg) {
        return own.equals(pkg) || "com.android.settings".equals(pkg) || "com.miui.securitycenter".equals(pkg);
    }
    static boolean show(Set<String> hidden, String own, String pkg, String cls) {
        return protectedPackage(own, pkg) || !hidden.contains(pkg + "/" + cls);
    }
    static void choose(Set<String> hidden, String own, String pkg, String cls, boolean visible) {
        String key = pkg + "/" + cls;
        if (visible || protectedPackage(own, pkg)) hidden.remove(key);
        else hidden.add(key);
    }
    // All-grid, substring and pinyin search use exactly the same visibility gate.
    static boolean matches(Set<String> hidden, String own, String pkg, String cls,
                           String searchBlob, String query) {
        return show(hidden, own, pkg, cls) && (query.isEmpty() || searchBlob.contains(query));
    }
    // Only the user's changed choices overwrite the latest saved state.
    static Set<String> merge(Set<String> latest, Set<String> original, Set<String> draft) {
        Set<String> out = new HashSet<>(latest);
        for (String key : original) if (!draft.contains(key)) out.remove(key);
        for (String key : draft) if (!original.contains(key)) out.add(key);
        return out;
    }
    private DesktopIconVisibility() {}
}

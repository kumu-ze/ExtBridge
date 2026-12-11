package com.extbridge.helper;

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
    private DesktopIconVisibility() {}
}

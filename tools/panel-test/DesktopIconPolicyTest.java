package com.extbridge.helper;
import java.util.*;
public final class DesktopIconPolicyTest {
    private static final String OWN = "test.fork.helper";
    static void check(boolean v) { if (!v) throw new AssertionError(); }
    public static void main(String[] args) {
        Set<String> stored = new HashSet<>(), draft = new HashSet<>(stored);
        String pkg = "test.player"; String cls = "Activity1";
        check(DesktopIconVisibility.show(stored, OWN, pkg, cls));
        DesktopIconVisibility.choose(draft, OWN, pkg, cls, false);
        check(DesktopIconVisibility.show(stored, OWN, pkg, cls)); // cancel
        stored = new HashSet<>(draft); // save / reload
        check(!DesktopIconVisibility.show(stored, OWN, pkg, cls));
        check(DesktopIconVisibility.show(stored, OWN, pkg, "Activity2"));
        String blob = "播放器 player test.player bofangqi bfq";
        for (String q : Arrays.asList("", "播放", "player", "test.player", "bofangqi", "bfq")) {
            check(!DesktopIconVisibility.matches(stored, OWN, pkg, cls, blob, q));
            check(DesktopIconVisibility.matches(stored, OWN, pkg, "Activity2", blob, q));
        }
        check(!DesktopIconVisibility.matches(stored, OWN, pkg, "Activity2", blob, "unrelated"));
        Set<String> prior = new HashSet<>(stored);
        Set<String> otherScreen = new HashSet<>(stored);
        DesktopIconVisibility.choose(otherScreen, OWN, pkg, "Activity2", false);
        DesktopIconVisibility.choose(draft, OWN, pkg, cls, true);
        Set<String> merged = DesktopIconVisibility.merge(otherScreen, prior, draft);
        check(merged.equals(Collections.singleton(pkg + "/Activity2")));
        check(otherScreen.size() == 2 && prior.size() == 1 && draft.isEmpty());
        for (String p : Arrays.asList(OWN, "com.android.settings", "com.miui.securitycenter")) {
            DesktopIconVisibility.choose(stored, OWN, p, cls, false);
            check(DesktopIconVisibility.show(stored, OWN, p, cls));
        }
        DesktopIconVisibility.choose(stored, OWN, pkg, cls, true);
        check(stored.isEmpty());
        check(DesktopIconVisibility.show(Collections.emptySet(), OWN, pkg, cls)); // reset/new app
        System.out.println("PASS: cancel/save/reload, grid + search, concurrent edits, restore defaults, protected settings and control entry");
    }
}

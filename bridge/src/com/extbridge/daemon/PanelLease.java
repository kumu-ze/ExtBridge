package com.extbridge.daemon;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** One reversible override on logical display 0. Only called by the authenticated daemon. */
final class PanelLease {
    // The child owns both OFF and RESET. Parent death closes its stdin, even on SIGKILL.
    // Fixed command vectors, bounded operations, no caller-supplied shell program or display ID.
    private static final String WATCH =
            "C=$1; T=$2; " +
            "help=$(timeout 3 \"$C\" display help </dev/null 2>&1) || exit 21; " +
            "case \"$help\" in *'power-off DISPLAY_ID'*) ;; *) exit 22;; esac; " +
            "case \"$help\" in *'power-reset DISPLAY_ID'*) ;; *) exit 23;; esac; " +
            "reset_panel() { for n in 1 2 3; do " +
            "timeout 2 \"$C\" display power-reset 0 </dev/null >/dev/null 2>&1 && return 0; done; return 1; }; " +
            "trap 'reset_panel' 0; trap 'exit 25' HUP INT TERM; " +
            "msg=$(timeout 3 \"$C\" display power-off 0 </dev/null 2>&1) || exit 24; " +
            "[ -z \"$msg\" ] || exit 24; " +
            "printf 'ARMED\\n'; " +
            "IFS= read -r -t \"$T\" why; " +
            "if reset_panel; then trap - 0; [ \"$why\" = manual ] && exit 0; exit 10; fi; exit 26";
    private final String shell, cmd;
    private final int trialSeconds, sessionSeconds;
    private Process guard;
    private boolean trial, verifiedEscape, needsReset;

    PanelLease() { this("/system/bin/sh", "/system/bin/cmd", 15, 900); }
    // Dependency injection is package-private for host tests; values never come from Binder.
    PanelLease(String shell, String cmd, int trialSeconds, int sessionSeconds) {
        this.shell = shell; this.cmd = cmd;
        this.trialSeconds = trialSeconds; this.sessionSeconds = sessionSeconds;
    }

    synchronized boolean start(boolean longer) {
        if (guard != null && guard.isAlive()) return false;
        if (!reap(false) || (longer && !verifiedEscape)) return false;
        if (!longer) verifiedEscape = false;
        try {
            Process p = new ProcessBuilder(shell, "-c", WATCH, "extbridge-panel", cmd,
                    Integer.toString(longer ? sessionSeconds : trialSeconds)).redirectErrorStream(true).start();
            guard = p;
            trial = !longer;
            BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
            while (!in.ready() && p.isAlive() && System.nanoTime() < end) Thread.sleep(15);
            if (in.ready() && "ARMED".equals(in.readLine()) && p.isAlive()) {
                needsReset = true;
                return true;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception ignored) {}
        // Never forcibly kill a child that might already have powered the display off.
        stop(false);
        return false;
    }

    private boolean reap(boolean manual) {
        if (guard != null) {
            if (guard.isAlive()) return false;
            int rc = guard.exitValue();
            if (rc == 0 || rc == 10) {
                if (manual && trial && rc == 0) verifiedEscape = true;
                needsReset = false;
            }
            guard = null;
        }
        if (!needsReset) return true;
        // If the watchdog itself was killed or reset failed, retain ownership and
        // allow restore to be retried. Don't start a second lease until clear.
        verifiedEscape = false;
        Process p = null;
        try {
            p = new ProcessBuilder("timeout", "3", cmd, "display", "power-reset", "0")
                    .redirectErrorStream(true).start();
            p.getOutputStream().close();
            if (p.waitFor(4, TimeUnit.SECONDS) && p.exitValue() == 0) needsReset = false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception ignored) {}
        return !needsReset;
    }

    synchronized boolean stop(boolean manual) {
        if (!manual) verifiedEscape = false;
        Process p = guard;
        if (p == null || !p.isAlive()) return reap(false);
        try {
            if (manual) {
                p.getOutputStream().write("manual\n".getBytes(StandardCharsets.US_ASCII));
                p.getOutputStream().flush();
            }
        } catch (Exception ignored) {
        } finally {
            try { p.getOutputStream().close(); } catch (Exception ignored) {}
        }
        try {
            if (!p.waitFor(8, TimeUnit.SECONDS)) return false;
            return reap(manual);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}

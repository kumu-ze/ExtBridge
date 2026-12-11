package com.extbridge.daemon;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
public final class PanelLeaseTest {
    static void check(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }
    public static void main(String[] a) throws Exception {
        PanelLease lease = new PanelLease("/bin/bash", a[0], 2, 4);
        Path dir = Paths.get(a[1]);
        Path log = dir.resolve("calls");
        if (a.length > 2 && "parent-death".equals(a[2])) {
            check(lease.start(false), "armed");
            Runtime.getRuntime().halt(0); // no shutdown hook, live pipe closed by OS
        }
        check(!lease.start(true), "long session without manual test");
        check(lease.start(false), "trial arm");
        check(!lease.start(false), "overlap must refuse");
        check(lease.stop(true), "manual recovery");
        check(lease.start(true), "verified escape unlocks long lease");
        check(lease.stop(false), "detach/exit cleanup");
        check(!lease.start(true), "detach clears prior trial");
        check(lease.start(false), "new trial");
        Thread.sleep(2300);
        check(!lease.start(true), "timeout is not manual proof");
        check(lease.stop(true), "idempotent restore");
        Files.createFile(dir.resolve("no-reset"));
        check(!lease.start(false), "missing reset must reject");
        check(Collections.frequency(Files.readAllLines(log), "power-off 0") == 3, "must not power off");
        Files.delete(dir.resolve("no-reset"));
        Files.createFile(dir.resolve("denied"));
        check(!lease.start(false), "denied OFF must not activate");
        Files.delete(dir.resolve("denied"));
        Files.createFile(dir.resolve("deny-reset"));
        check(lease.start(false), "trial for reset failure");
        check(!lease.stop(true), "reset failure must not be reported as success");
        check(!lease.start(true), "failed recovery is not manual proof");
        Files.delete(dir.resolve("deny-reset"));
        check(lease.stop(true), "manual retry after reset recovered");
        Files.delete(log);
        Process child = new ProcessBuilder(System.getProperty("java.home") + "/bin/java","-cp",
                System.getProperty("java.class.path"), PanelLeaseTest.class.getName(),a[0],a[1],"parent-death").start();
        check(child.waitFor(10, TimeUnit.SECONDS) && child.exitValue()==0, "unexpected parent exit");
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
        while (!Files.readAllLines(log).contains("power-reset 0") && System.nanoTime()<end) Thread.sleep(15);
        check(Files.readAllLines(log).equals(Arrays.asList("power-off 0","power-reset 0")), "EOF must reset display 0");
        System.out.println("PASS: manual recovery, timeout, detach, peer death, overlap, invalid capability, permission errors and no external target");
    }
}

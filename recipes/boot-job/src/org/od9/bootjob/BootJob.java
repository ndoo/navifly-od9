package org.od9.bootjob;

import android.util.Slog;

/** Run by init at post-fs-data through app_process; see od9-bootjob.rc. */
public final class BootJob {
    private static final String TAG = "od9-bootjob";

    private BootJob() {
    }

    public static void main(String[] args) {
        boolean failed = false;
        try {
            report("panel timing: " + PanelTiming.run());
        } catch (Throwable t) {
            failed = true;
            Slog.e(TAG, "panel timing failed", t);
        }
        try {
            report("phenotype.db: " + Phenotype.run(args.length > 0 ? args[0] : Phenotype.DB));
        } catch (Throwable t) {
            failed = true;
            Slog.e(TAG, "phenotype.db failed", t);
        }
        System.exit(failed ? 1 : 0);
    }

    private static void report(String msg) {
        Slog.i(TAG, msg);
        System.out.println(msg);
    }
}

package org.od9.bootjob;

import com.autochips.metazone.AtcMetazone;

final class PanelTiming {
    private static final int CLOCK = 0x101DC;
    private static final int FRONT_PORCH = 0x101E4;
    // {entry, stock value, 60 Hz value}
    private static final int[][] ENTRIES = {
        {CLOCK, 142, 152},
        {FRONT_PORCH, 240, 91},
    };

    private PanelTiming() {
    }

    static String run() {
        int[] now = new int[ENTRIES.length];
        for (int i = 0; i < ENTRIES.length; i++) {
            int[] v = new int[1];
            int rc = AtcMetazone.readval(ENTRIES[i][0], v);
            if (rc != 4) {
                return String.format("reading 0x%x returned %d; left unchanged", ENTRIES[i][0], rc);
            }
            now[i] = v[0];
        }
        String current = String.format("clock %d MHz, front porch %d", now[0], now[1]);
        boolean done = true;
        for (int i = 0; i < ENTRIES.length; i++) {
            if (now[i] != ENTRIES[i][1] && now[i] != ENTRIES[i][2]) {
                return current + " is neither the stock nor the 60 Hz timing; left unchanged";
            }
            done &= now[i] == ENTRIES[i][2];
        }
        if (done) {
            return current + "; left unchanged";
        }
        for (int i = 0; i < ENTRIES.length; i++) {
            if (now[i] != ENTRIES[i][2]) {
                AtcMetazone.writeval(ENTRIES[i][0], ENTRIES[i][2]);
            }
        }
        int flush = AtcMetazone.flush(true);
        StringBuilder back = new StringBuilder();
        boolean ok = true;
        for (int[] e : ENTRIES) {
            int[] v = new int[1];
            AtcMetazone.readval(e[0], v);
            ok &= v[0] == e[2];
            back.append(String.format(" 0x%x=%d", e[0], v[0]));
        }
        return String.format("%s -> 152 MHz, 91 (flush=%d, read back%s)%s; applies at the next boot",
                current, flush, back, ok ? "" : " MISMATCH");
    }
}

package org.od9.metazone;

import com.autochips.metazone.AtcMetazone;

public final class Metazone {
    // Panel timing entries only: other METAZONE entries hold the boot counter and LK flags.
    private static final int SET_FIRST = 0x101DA;
    private static final int SET_LAST = 0x101EA;

    public static void main(String[] args) {
        if (args.length >= 2 && args[0].equals("get")) {
            for (int i = 1; i < args.length; i++) {
                int index = Integer.decode(args[i]);
                int[] value = new int[1];
                int rc = AtcMetazone.readval(index, value);
                System.out.printf("0x%x %d rc=%d%n", index, value[0], rc);
            }
        } else if (args.length == 3 && args[0].equals("set")) {
            int index = Integer.decode(args[1]);
            int value = Integer.decode(args[2]);
            if (index < SET_FIRST || index > SET_LAST) {
                System.out.printf("refused: 0x%x is outside 0x%x-0x%x%n", index, SET_FIRST, SET_LAST);
                System.exit(2);
            }
            int rc = AtcMetazone.writeval(index, value);
            int flush = AtcMetazone.flush(true);
            int[] back = new int[1];
            AtcMetazone.readval(index, back);
            System.out.printf("0x%x <- %d rc=%d flush=%d readback=%d%n", index, value, rc, flush, back[0]);
            if (back[0] != value) {
                System.exit(1);
            }
        } else {
            System.out.println("usage: get <index>... | set <index> <value>");
            System.exit(2);
        }
    }
}

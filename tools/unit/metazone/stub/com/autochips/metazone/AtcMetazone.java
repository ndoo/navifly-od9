package com.autochips.metazone;

public class AtcMetazone {
    public static native int readval(int index, int[] out);
    public static native int writeval(int index, int value);
    public static native int flush(boolean sync);
}

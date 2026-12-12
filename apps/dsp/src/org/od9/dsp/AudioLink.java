package org.od9.dsp;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.Parcel;

/** Client of the vendor audio service (com.jancar.services, interface IAudio). */
final class AudioLink implements ServiceConnection {
    static final int ID_VOLUME = 10, ID_BALANCE_FADE = 24, ID_LOUDNESS = 27, ID_BASS_SWITCH = 52,
            ID_TREBLE = 1000, ID_BASS = 1002;
    static final int NO_VALUE = Integer.MIN_VALUE;

    private static final String DESCRIPTOR = "com.jancar.services.audio.IAudio";
    static final int[] SOC_CHANNELS = {1, 3, 4, 5};
    private static final int TX_MIN = 5, TX_MAX = 6, TX_GET = 8, TX_SET = 9;
    private static final double VOLUME_STEP_DB = 1.25;
    private static final int TX_PRE_MAX = 13, TX_PRE_DEFAULT = 14, TX_PRE_SET = 16;

    private final Context context;
    private final Runnable onChange;
    private IBinder binder;

    AudioLink(Context context, Runnable onChange) {
        this.context = context;
        this.onChange = onChange;
    }

    boolean bind() {
        Intent i = new Intent("com.jancar.services.action.audio").setPackage("com.jancar.services");
        try {
            return context.bindService(i, this, Context.BIND_AUTO_CREATE);
        } catch (RuntimeException e) {
            return false;
        }
    }

    boolean connected() {
        return binder != null;
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder service) {
        binder = service;
        onChange.run();
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        binder = null;
        onChange.run();
    }

    private int call(int tx, int id, int value, boolean hasValue) {
        IBinder b = binder;
        if (b == null) {
            return NO_VALUE;
        }
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeInt(id);
            if (hasValue) {
                data.writeInt(value);
            }
            b.transact(tx, data, reply, 0);
            reply.readException();
            return hasValue ? 0 : reply.readInt();
        } catch (Exception e) {
            return NO_VALUE;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    int get(int id) {
        return call(TX_GET, id, 0, false);
    }

    int min(int id) {
        return call(TX_MIN, id, 0, false);
    }

    int max(int id) {
        return call(TX_MAX, id, 0, false);
    }

    boolean set(int id, int value) {
        return call(TX_SET, id, value, true) == 0;
    }

    private float preVolume(int tx, int channel) {
        IBinder b = binder;
        if (b == null) {
            return Float.NaN;
        }
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeInt(channel);
            b.transact(tx, data, reply, 0);
            reply.readException();
            return reply.readFloat();
        } catch (Exception e) {
            return Float.NaN;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    static double volumeSteps(double gainDb) {
        return Math.rint(gainDb / VOLUME_STEP_DB);
    }

    /** Raises a source's pre-volume by whole volume steps; returns the dB applied. */
    double setPreVolume(int channel, double gainDb) {
        float def = preVolume(TX_PRE_DEFAULT, channel), max = preVolume(TX_PRE_MAX, channel);
        IBinder b = binder;
        if (b == null || Float.isNaN(def) || Float.isNaN(max)) {
            return 0;
        }
        float value = (float) Math.min(max, def + volumeSteps(gainDb));
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeInt(channel);
            data.writeFloat(value);
            b.transact(TX_PRE_SET, data, reply, 0);
            reply.readException();
            return (value - def) * VOLUME_STEP_DB;
        } catch (Exception e) {
            return 0;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    static int balance(int packed) {
        return (packed >> 16) - 100;
    }

    static int fade(int packed) {
        return (packed & 0xffff) - 100;
    }

    static int pack(int balance, int fade) {
        return ((balance + 100) << 16) | (fade + 100);
    }
}

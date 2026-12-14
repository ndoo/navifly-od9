package org.od9.dsp;

import android.media.audiofx.AudioEffect;

import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.UUID;

/** Handle on the od9dsp effect attached to the global output mix. */
final class Effect {
    static final UUID TYPE = UUID.fromString("6ff80a71-f149-419a-ab62-f412229b739a");
    static final UUID IMPL = UUID.fromString("4d759a99-993b-46ea-8931-94511562ab2b");
    private static final int PARAM_COEFS = 0, PARAM_VERSION = 1, PARAM_WIDTH = 2, PARAM_RATE = 3,
            PARAM_POLARITY = 4;

    private AudioEffect fx;
    private Method setParameter, getParameter;
    private int version;
    String error = "not created";

    static boolean installed() {
        try {
            for (AudioEffect.Descriptor d : AudioEffect.queryEffects()) {
                if (IMPL.equals(d.uuid)) {
                    return true;
                }
            }
        } catch (RuntimeException e) {
            return false;
        }
        return false;
    }

    boolean ready() {
        return fx != null;
    }

    boolean create() {
        release();
        try {
            if (!installed()) {
                error = "effect library is not installed";
                return false;
            }
            fx = AudioEffect.class
                    .getConstructor(UUID.class, UUID.class, int.class, int.class)
                    .newInstance(TYPE, IMPL, 0, 0);
            setParameter = AudioEffect.class.getMethod("setParameter", byte[].class, byte[].class);
            getParameter = AudioEffect.class.getMethod("getParameter", byte[].class, byte[].class);
            version = getInt(PARAM_VERSION);
            error = null;
            return true;
        } catch (Exception e) {
            Throwable c = e.getCause() != null ? e.getCause() : e;
            error = String.valueOf(c);
            fx = null;
            return false;
        }
    }

    private static byte[] id(int param) {
        return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(param).array();
    }

    private int getInt(int param) {
        byte[] v = new byte[4];
        try {
            int r = (Integer) getParameter.invoke(fx, id(param), v);
            return r < 0 ? 0 : ByteBuffer.wrap(v).order(ByteOrder.LITTLE_ENDIAN).getInt();
        } catch (Exception e) {
            return 0;
        }
    }

    /** The stereo width stage came with version 2 of the library. */
    boolean hasWidth() {
        return version >= 2;
    }

    /** The polarity switch per channel came with version 5. */
    boolean hasPolarity() {
        return version >= 5;
    }

    /** Sections the library takes: 64 from version 4, 24 in version 3, 16 before. */
    int capacity() {
        return version >= 4 ? 64 : version >= 3 ? 24 : 16;
    }

    /** Sample rate the effect runs at, or 0 when the library does not tell. */
    int rate() {
        return version >= 2 ? getInt(PARAM_RATE) : 0;
    }

    void release() {
        if (fx != null) {
            try {
                fx.release();
            } catch (RuntimeException e) {
                // already gone
            }
            fx = null;
        }
    }

    /** False once the audio server has dropped the effect. */
    boolean alive() {
        if (fx == null) {
            return false;
        }
        try {
            if (fx.setEnabled(fx.getEnabled()) == AudioEffect.SUCCESS) {
                return true;
            }
        } catch (RuntimeException e) {
            error = String.valueOf(e);
        }
        release();
        return false;
    }

    boolean off() {
        if (fx == null) {
            return false;
        }
        try {
            fx.setEnabled(false);
            return true;
        } catch (RuntimeException e) {
            error = String.valueOf(e);
            release();
            return false;
        }
    }

    /** polarity has a bit per channel to invert, bit 0 for left. */
    boolean on(List<Biquad> sections, double preGainDb, double width, int polarity) {
        if (fx == null || sections.size() > capacity()) {
            return false;
        }
        ByteBuffer v = ByteBuffer.allocate(12 + 40 * sections.size()).order(ByteOrder.LITTLE_ENDIAN);
        v.putDouble(Math.pow(10, preGainDb / 20)).putInt(sections.size());
        for (Biquad s : sections) {
            v.putDouble(s.b0).putDouble(s.b1).putDouble(s.b2).putDouble(s.a1).putDouble(s.a2);
        }
        try {
            if (hasWidth()) {
                setParameter.invoke(fx, id(PARAM_WIDTH), ByteBuffer.allocate(8)
                        .order(ByteOrder.LITTLE_ENDIAN).putDouble(width).array());
            }
            if (hasPolarity()) {
                setParameter.invoke(fx, id(PARAM_POLARITY), id(polarity));
            }
            int r = (Integer) setParameter.invoke(fx, id(PARAM_COEFS), v.array());
            if (r != 0) {
                error = "setParameter " + r;
                release();
                return false;
            }
            fx.setEnabled(true);
            return true;
        } catch (Exception e) {
            error = String.valueOf(e.getCause() != null ? e.getCause() : e);
            release();
            return false;
        }
    }
}

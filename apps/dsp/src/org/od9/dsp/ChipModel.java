package org.od9.dsp;

/** Model of the PT2313-class tone controls and loudness; defaults follow the TDA7313 reference circuit. */
final class ChipModel {
    static final int STEPS = 7;
    static final double STEP_DB = 2;

    double bassF = 101, bassQ = 1.4;
    double trebleF = 3200, trebleQ = 0.5;
    double loudF = 250, loudQ = 0.5;

    Band bassBand(double gain) {
        return new Band(Biquad.PEAK, bassF, gain, bassQ, Band.CHIP_BASS);
    }

    Band trebleBand(double gain) {
        return new Band(Biquad.HIGH_SHELF, trebleF, gain, trebleQ, Band.CHIP_TREBLE);
    }

    boolean matches(Band b) {
        if (b.chip == Band.CHIP_BASS) {
            return b.type == Biquad.PEAK && b.f == bassF && b.q == bassQ;
        }
        return b.chip == Band.CHIP_TREBLE && b.type == Biquad.HIGH_SHELF && b.f == trebleF
                && b.q == trebleQ;
    }

    static double loudnessBoost(double attenuationDb) {
        if (attenuationDb <= 0) {
            return 0;
        }
        if (attenuationDb <= 10) {
            return 0.2 * attenuationDb;
        }
        return Math.min(20, 2 + 0.6 * (attenuationDb - 10));
    }

    private static final double[] VOLUME_ATT = {
            78.75, 63.75, 60, 55, 51.25, 46.25, 41.25, 37.5, 33.75, 30, 27.5,
            23.75, 23.75, 22.5, 21.25, 20, 18.75, 18.75, 17.5, 17.5, 16.25,
            15, 15, 13.75, 12.5, 11.25, 11.25, 11.25, 10, 10, 8.75,
            7.5, 7.5, 6.25, 5, 3.75, 3.75, 3.75, 2.5, 2.5, 1.25};

    /** With the recipes/dsp volume curve (range other than 0-40) index n is chip code max - n. */
    static double attenuationForVolume(int index, int max) {
        if (max != 40) {
            return index <= 0 ? 78.75 : (max - Math.min(max, index)) * 1.25;
        }
        return VOLUME_ATT[Math.max(0, Math.min(40, index))];
    }

    /** The stock driver maps service value v (0-20) to tone step v * 15 / 21 of 15. */
    static int serviceValue(int pos) {
        return ((pos + STEPS) * 7 + 4) / 5;
    }

    static int position(int serviceValue) {
        int p = serviceValue * 5 / 7 - STEPS;
        return Math.max(-STEPS, Math.min(STEPS, p));
    }
}

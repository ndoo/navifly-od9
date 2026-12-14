package org.od9.dsp;

import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;

import java.io.IOException;

/** Plays a test signal (or silence) and records it. */
final class Sweep {
    private static final int N = Measure.N, FS = Measure.FS;

    private Sweep() {
    }

    static final class Take {
        double[] samples;
        double peak;
        /** Product name of the input the system routed the recording to, or null. */
        String routedInput;
        /** AudioDeviceInfo type of that input, or 0. */
        int routedType;
    }

    private static final class Player extends Thread {
        final AudioTrack track;
        final short[] pcm;
        volatile RuntimeException failure;

        Player(AudioTrack track, short[] pcm) {
            this.track = track;
            this.pcm = pcm;
        }

        @Override
        public void run() {
            try {
                track.play();
                track.write(pcm, 0, pcm.length);
            } catch (RuntimeException e) {
                failure = e;
            }
        }
    }

    /** Records N samples from the input while the Measure sweep (or silence) plays on the output. */
    static Take record(AudioManager am, AudioDeviceInfo in, AudioDeviceInfo out, boolean play)
            throws IOException {
        short[] pcm = null;
        if (play) {
            double[] sig = Measure.signal();
            pcm = new short[N * 2];
            for (int i = 0; i < N; i++) {
                short v = (short) Math.round(sig[i] * 32767);
                pcm[2 * i] = v;
                pcm[2 * i + 1] = v;
            }
        }
        return record(am, in, out, pcm, N, -1, null);
    }

    /**
     * Records n samples while the interleaved stereo signal (or silence, for null) plays; the
     * action runs once, when the recording has reached sample actionAt.
     */
    static Take record(AudioManager am, AudioDeviceInfo in, AudioDeviceInfo out, short[] pcm, int n,
            int actionAt, Runnable action) throws IOException {
        boolean play = pcm != null;
        int minRec = AudioRecord.getMinBufferSize(FS, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord rec = new AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.UNPROCESSED)
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(FS)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(Math.max(minRec, FS)).build();
        AudioTrack track = null;
        Player player = null;
        AudioManager.OnAudioFocusChangeListener focus = change -> { };
        boolean focused = false;
        try {
            if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                throw new IOException("the recorder did not open");
            }
            if (in != null) {
                rec.setPreferredDevice(in);
            }
            if (play) {
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setAudioFormat(new AudioFormat.Builder().setSampleRate(FS)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .setBufferSizeInBytes(FS).build();
                if (track.getState() != AudioTrack.STATE_INITIALIZED) {
                    throw new IOException("the player did not open");
                }
                if (out != null) {
                    track.setPreferredDevice(out);
                }
                focused = am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC,
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
                player = new Player(track, pcm);
            }
            rec.startRecording();
            if (rec.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                throw new IOException("the microphone input is in use");
            }
            if (player != null) {
                player.start();
            }
            short[] buf = new short[n];
            int got = 0;
            while (got < n) {
                int r = rec.read(buf, got, Math.min(4800, n - got));
                if (r <= 0) {
                    throw new IOException("recording stopped (" + r + ")");
                }
                got += r;
                if (action != null && got >= actionAt) {
                    action.run();
                    action = null;
                }
                if (Thread.currentThread().isInterrupted()) {
                    throw new IOException("cancelled");
                }
                if (player != null && player.failure != null) {
                    throw new IOException("playback failed: " + player.failure.getMessage());
                }
            }
            Take t = new Take();
            AudioDeviceInfo routed = rec.getRoutedDevice();
            t.routedInput = routed == null ? null : String.valueOf(routed.getProductName());
            t.routedType = routed == null ? 0 : routed.getType();
            t.samples = new double[n];
            for (int i = 0; i < n; i++) {
                t.samples[i] = buf[i] / 32768.0;
                t.peak = Math.max(t.peak, Math.abs(t.samples[i]));
            }
            return t;
        } finally {
            rec.release();
            if (track != null) {
                if (player != null && player.isAlive()) {
                    try {
                        // unblocks the writer
                        track.pause();
                        track.flush();
                    } catch (IllegalStateException e) {
                        // not started
                    }
                    boolean interrupted = Thread.interrupted();
                    try {
                        player.join(2000);
                    } catch (InterruptedException e) {
                        interrupted = true;
                    }
                    if (interrupted) {
                        Thread.currentThread().interrupt();
                    }
                }
                track.release();
            }
            if (focused) {
                am.abandonAudioFocus(focus);
            }
        }
    }
}

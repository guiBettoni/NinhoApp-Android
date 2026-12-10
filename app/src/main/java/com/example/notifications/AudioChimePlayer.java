package com.example.notifications;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

public final class AudioChimePlayer {
    private static final int SAMPLE_RATE = 44_100;

    private AudioChimePlayer() {}

    public static void playGentleChime(boolean muted) {
        if (muted) return;
        Thread t = new Thread(() -> {
            try {
                double[] notes = {523.25, 659.25, 783.99}; // C5, E5, G5
                double noteOffsetSec = 0.14;
                double noteDurationSec = 0.85;
                double totalSec = (notes.length - 1) * noteOffsetSec + noteDurationSec + 0.05;
                int numSamples = (int) (SAMPLE_RATE * totalSec);
                short[] buffer = new short[numSamples];

                for (int i = 0; i < numSamples; i++) {
                    double time = (double) i / SAMPLE_RATE;
                    double sample = 0.0;
                    for (int idx = 0; idx < notes.length; idx++) {
                        double start = idx * noteOffsetSec;
                        double localT = time - start;
                        if (localT >= 0.0 && localT <= noteDurationSec) {
                            double attack = Math.max(0.0, Math.min(1.0, localT / 0.045));
                            double decay = Math.exp(-4.2 * localT);
                            sample += Math.sin(2.0 * Math.PI * notes[idx] * localT) * attack * decay * 0.16;
                        }
                    }
                    double clamped = Math.max(-0.95, Math.min(0.95, sample));
                    buffer[i] = (short) (clamped * Short.MAX_VALUE);
                }

                AudioTrack track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build())
                        .setBufferSizeInBytes(buffer.length * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build();

                track.write(buffer, 0, buffer.length);
                track.play();
                Thread.sleep((long) (totalSec * 1000) + 100L);
                track.stop();
                track.release();
            } catch (Exception ignored) {
            }
        });
        t.setDaemon(true);
        t.start();
    }
}

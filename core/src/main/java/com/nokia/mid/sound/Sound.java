package com.nokia.mid.sound;

import jemu.core.AudioBackend;
import jemu.core.Emulator;

/** API de sonido de Nokia. Los WAV se reproducen; los tonos se ignoran. */
public class Sound {
    public static final int FORMAT_TONE = 1, FORMAT_WAV = 5;
    public static final int SOUND_PLAYING = 0, SOUND_STOPPED = 1, SOUND_UNINITIALIZED = 3;

    private AudioBackend backend;
    private int state = SOUND_UNINITIALIZED;
    private int gain = 255;
    private SoundListener listener;

    public Sound(byte[] data, int type) {
        init(data, type);
    }

    public Sound(int freq, long duration) {
        init(freq, duration);
    }

    public static int getConcurrentSoundCount(int type) {
        return 1;
    }

    public static int[] getSupportedFormats() {
        return new int[]{FORMAT_TONE, FORMAT_WAV};
    }

    public void init(byte[] data, int type) {
        release();
        if (type == FORMAT_WAV && data != null) {
            try {
                backend = Emulator.get().platform.createAudio(data, "audio/x-wav");
            } catch (Throwable t) {
                backend = null;
            }
        }
        state = SOUND_STOPPED;
    }

    public void init(int freq, long duration) {
        release();
        state = SOUND_STOPPED;
    }

    public void play(int loop) {
        if (backend != null) {
            backend.setLoopCount(loop == 0 ? -1 : loop);
            backend.start();
        }
        setState(SOUND_PLAYING);
        if (backend == null) setState(SOUND_STOPPED);
    }

    public void resume() {
        if (backend != null) backend.start();
        setState(SOUND_PLAYING);
    }

    public void stop() {
        if (backend != null) backend.stop();
        setState(SOUND_STOPPED);
    }

    public void release() {
        if (backend != null) backend.close();
        backend = null;
        state = SOUND_UNINITIALIZED;
    }

    public int getState() {
        return state;
    }

    public void setGain(int gain) {
        this.gain = Math.max(0, Math.min(255, gain));
        if (backend != null) backend.setLevel(this.gain * 100 / 255);
    }

    public int getGain() {
        return gain;
    }

    public void setSoundListener(SoundListener l) {
        listener = l;
    }

    private void setState(int s) {
        state = s;
        if (listener != null) listener.soundStateChanged(this, s);
    }
}

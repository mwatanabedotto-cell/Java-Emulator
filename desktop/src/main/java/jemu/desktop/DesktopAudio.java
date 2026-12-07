package jemu.desktop;

import java.io.ByteArrayInputStream;

import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.BooleanControl;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;

import jemu.core.AudioBackend;

/** Audio con javax.sound: MIDI (Sequencer) y WAV (Clip). Otros formatos se ignoran. */
final class DesktopAudio {
    private DesktopAudio() {
    }

    static AudioBackend create(byte[] data, String type) {
        String t = type == null ? "" : type.toLowerCase();
        try {
            if (t.contains("mid")) return new Midi(data);
            if (t.contains("wav")) return new Wav(data);
        } catch (Throwable e) {
            System.err.println("[jemu] No se pudo preparar el audio " + type + ": " + e);
        }
        return null;
    }

    private static final class Midi implements AudioBackend {
        private final Sequence sequence;
        private Sequencer seq;
        private int loops = 1;
        private Runnable onEnd;
        private boolean muted;

        Midi(byte[] data) throws Exception {
            sequence = MidiSystem.getSequence(new ByteArrayInputStream(data));
        }

        private synchronized Sequencer sequencer() throws Exception {
            if (seq == null) {
                seq = MidiSystem.getSequencer(true);
                seq.open();
                seq.setSequence(sequence);
                seq.addMetaEventListener((MetaMessage m) -> {
                    if (m.getType() == 47 && onEnd != null) onEnd.run(); // fin de pista
                });
            }
            return seq;
        }

        public void start() {
            try {
                Sequencer s = sequencer();
                if (s.getTickPosition() >= s.getTickLength()) s.setTickPosition(0);
                s.setLoopStartPoint(0);
                s.setLoopEndPoint(-1);
                s.setLoopCount(loops == -1 ? Sequencer.LOOP_CONTINUOUSLY : Math.max(0, loops - 1));
                if (!muted) s.start();
            } catch (Throwable e) {
                System.err.println("[jemu] MIDI: " + e);
            }
        }

        public synchronized void stop() {
            if (seq != null && seq.isOpen()) seq.stop();
        }

        public synchronized void close() {
            if (seq != null) seq.close();
            seq = null;
        }

        public void setLoopCount(int count) {
            loops = count;
        }

        public void setLevel(int level) {
        }

        public void setMute(boolean mute) {
            muted = mute;
            if (mute) stop();
        }

        public long getDuration() {
            return sequence.getMicrosecondLength();
        }

        public synchronized long getMediaTime() {
            return seq != null ? seq.getMicrosecondPosition() : 0;
        }

        public synchronized void setMediaTime(long micros) {
            if (seq != null) seq.setMicrosecondPosition(micros);
        }

        public void setEndListener(Runnable r) {
            onEnd = r;
        }
    }

    private static final class Wav implements AudioBackend {
        private final Clip clip;
        private int loops = 1;
        private Runnable onEnd;
        private volatile boolean stopping;

        Wav(byte[] data) throws Exception {
            AudioInputStream in = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data));
            clip = AudioSystem.getClip();
            clip.open(in);
            clip.addLineListener(ev -> {
                if (ev.getType() == LineEvent.Type.STOP && !stopping && onEnd != null) onEnd.run();
            });
        }

        public void start() {
            stopping = false;
            if (clip.getFramePosition() >= clip.getFrameLength()) clip.setFramePosition(0);
            if (loops == 1) clip.start();
            else clip.loop(loops == -1 ? Clip.LOOP_CONTINUOUSLY : loops - 1);
        }

        public void stop() {
            stopping = true;
            clip.stop();
        }

        public void close() {
            stopping = true;
            clip.close();
        }

        public void setLoopCount(int count) {
            loops = count;
        }

        public void setLevel(int level) {
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl c = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                float db = level <= 0 ? c.getMinimum() : (float) (20 * Math.log10(level / 100.0));
                c.setValue(Math.max(c.getMinimum(), Math.min(c.getMaximum(), db)));
            }
        }

        public void setMute(boolean mute) {
            if (clip.isControlSupported(BooleanControl.Type.MUTE)) {
                ((BooleanControl) clip.getControl(BooleanControl.Type.MUTE)).setValue(mute);
            }
        }

        public long getDuration() {
            return clip.getMicrosecondLength();
        }

        public long getMediaTime() {
            return clip.getMicrosecondPosition();
        }

        public void setMediaTime(long micros) {
            clip.setMicrosecondPosition(micros);
        }

        public void setEndListener(Runnable r) {
            onEnd = r;
        }
    }
}

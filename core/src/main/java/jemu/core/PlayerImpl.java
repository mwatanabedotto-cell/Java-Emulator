package jemu.core;

import java.util.Vector;

import javax.microedition.media.Control;
import javax.microedition.media.MediaException;
import javax.microedition.media.Player;
import javax.microedition.media.PlayerListener;
import javax.microedition.media.TimeBase;
import javax.microedition.media.control.ToneControl;
import javax.microedition.media.control.VolumeControl;

/** Implementación de Player sobre un AudioBackend de la plataforma (o en silencio si es null). */
public final class PlayerImpl implements Player {
    private final AudioBackend backend;
    private final String contentType;
    private final Vector<PlayerListener> listeners = new Vector<>();
    private int state = UNREALIZED;
    private int loopCount = 1;
    private int level = 100;
    private boolean muted;
    private TimeBase timeBase;

    private final VolumeControl volume = new VolumeControl() {
        public void setMute(boolean mute) {
            muted = mute;
            if (backend != null) backend.setMute(mute);
        }

        public boolean isMuted() {
            return muted;
        }

        public int setLevel(int l) {
            level = Math.max(0, Math.min(100, l));
            if (backend != null) backend.setLevel(level);
            fire(PlayerListener.VOLUME_CHANGED, this);
            return level;
        }

        public int getLevel() {
            return level;
        }
    };

    private final ToneControl tone = new ToneControl() {
        public void setSequence(byte[] sequence) {
        }
    };

    public PlayerImpl(AudioBackend backend, String contentType) {
        this.backend = backend;
        this.contentType = contentType;
        if (backend != null) {
            backend.setEndListener(new Runnable() {
                public void run() {
                    synchronized (PlayerImpl.this) {
                        if (state == STARTED) state = PREFETCHED;
                    }
                    fire(PlayerListener.END_OF_MEDIA, Long.valueOf(getMediaTime()));
                }
            });
        }
    }

    private void checkClosed() {
        if (state == CLOSED) throw new IllegalStateException("Player cerrado");
    }

    private void fire(final String event, final Object data) {
        if (listeners.isEmpty()) return;
        Emulator e = Emulator.getOrNull();
        Runnable r = new Runnable() {
            public void run() {
                for (int i = 0; i < listeners.size(); i++) {
                    listeners.elementAt(i).playerUpdate(PlayerImpl.this, event, data);
                }
            }
        };
        if (e != null && e.isRunning()) e.getEvents().post(r);
    }

    public synchronized void realize() throws MediaException {
        checkClosed();
        if (state == UNREALIZED) state = REALIZED;
    }

    public synchronized void prefetch() throws MediaException {
        realize();
        if (state == REALIZED) state = PREFETCHED;
    }

    public void start() throws MediaException {
        synchronized (this) {
            prefetch();
            if (state == STARTED) return;
            state = STARTED;
        }
        if (backend != null) {
            backend.setLoopCount(loopCount);
            backend.start();
        }
        fire(PlayerListener.STARTED, Long.valueOf(getMediaTime()));
        if (backend == null && loopCount != -1) {
            // sin audio real: terminamos enseguida para no bloquear juegos que esperan END_OF_MEDIA
            synchronized (this) {
                state = PREFETCHED;
            }
            fire(PlayerListener.END_OF_MEDIA, Long.valueOf(0));
        }
    }

    public void stop() throws MediaException {
        synchronized (this) {
            checkClosed();
            if (state != STARTED) return;
            state = PREFETCHED;
        }
        if (backend != null) backend.stop();
        fire(PlayerListener.STOPPED, Long.valueOf(getMediaTime()));
    }

    public void deallocate() {
        checkClosed();
        try {
            stop();
        } catch (MediaException ignored) {
        }
        synchronized (this) {
            if (state == PREFETCHED) state = REALIZED;
        }
    }

    public void close() {
        synchronized (this) {
            if (state == CLOSED) return;
            state = CLOSED;
        }
        if (backend != null) backend.close();
        fire(PlayerListener.CLOSED, null);
    }

    public void setTimeBase(TimeBase master) throws MediaException {
        timeBase = master;
    }

    public TimeBase getTimeBase() {
        return timeBase;
    }

    public long setMediaTime(long now) throws MediaException {
        checkClosed();
        if (backend != null) backend.setMediaTime(Math.max(0, now));
        return getMediaTime();
    }

    public long getMediaTime() {
        return backend != null ? backend.getMediaTime() : 0;
    }

    public synchronized int getState() {
        return state;
    }

    public long getDuration() {
        return backend != null ? backend.getDuration() : TIME_UNKNOWN;
    }

    public String getContentType() {
        return contentType;
    }

    public void setLoopCount(int count) {
        if (count == 0) throw new IllegalArgumentException();
        loopCount = count;
    }

    public void addPlayerListener(PlayerListener l) {
        if (l != null) listeners.addElement(l);
    }

    public void removePlayerListener(PlayerListener l) {
        listeners.removeElement(l);
    }

    public Control[] getControls() {
        return new Control[]{volume, tone};
    }

    public Control getControl(String type) {
        if (type == null) throw new IllegalArgumentException();
        if (type.endsWith("VolumeControl")) return volume;
        if (type.endsWith("ToneControl")) return tone;
        return null;
    }
}

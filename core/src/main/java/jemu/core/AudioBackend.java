package jemu.core;

/** Reproductor de audio nativo usado por javax.microedition.media.Player. */
public interface AudioBackend {
    void start();

    void stop();

    void close();

    /** -1 = infinito. */
    void setLoopCount(int count);

    /** 0..100 */
    void setLevel(int level);

    void setMute(boolean mute);

    /** Microsegundos, o -1 si es desconocido. */
    long getDuration();

    long getMediaTime();

    void setMediaTime(long micros);

    /** Se invoca cuando termina la reproducción (todas las repeticiones). */
    void setEndListener(Runnable onEnd);
}

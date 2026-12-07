package jemu.core;

import java.io.File;
import java.io.IOException;

/**
 * Todo lo que depende del sistema anfitrión (PC/Swing, Android...).
 * El núcleo dibuja por software en un framebuffer ARGB; la plataforma solo
 * decodifica imágenes, rasteriza texto, muestra el framebuffer y reproduce audio.
 */
public interface Platform {

    /** Decodifica PNG/JPEG/GIF a píxeles ARGB. */
    DecodedImage decodeImage(byte[] data, int offset, int length) throws IOException;

    /** Crea el rasterizador de una fuente MIDP (constantes de javax.microedition.lcdui.Font). */
    FontBackend createFont(int face, int style, int size);

    /** Muestra el framebuffer completo (ARGB, ancho*alto). Puede llamarse desde cualquier hilo. */
    void present(int[] pixels, int width, int height);

    /** Pide texto al usuario (TextBox/TextField). La respuesta llega por el callback; null = cancelado. */
    void requestTextInput(String title, String text, int maxSize, int constraints, TextInputCallback callback);

    /** Crea un reproductor de audio, o null si el formato no está soportado (el juego seguirá en silencio). */
    AudioBackend createAudio(byte[] data, String contentType);

    /** Carpeta para guardar los RecordStore de los juegos. */
    File getStorageDir();

    /** MIDlet.platformRequest: abrir URL, llamar, etc. */
    boolean platformRequest(String url);

    void vibrate(int durationMs);

    /** El MIDlet terminó (notifyDestroyed) o falló al arrancar. */
    void midletExited(Throwable error);
}

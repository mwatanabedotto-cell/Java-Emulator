package javax.microedition.media;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import jemu.core.AudioBackend;
import jemu.core.Emulator;
import jemu.core.PlayerImpl;

public final class Manager {
    public static final String TONE_DEVICE_LOCATOR = "device://tone";
    public static final String MIDI_DEVICE_LOCATOR = "device://midi";

    private Manager() {
    }

    public static String[] getSupportedContentTypes(String protocol) {
        return new String[]{"audio/midi", "audio/x-wav", "audio/x-tone-seq"};
    }

    public static String[] getSupportedProtocols(String contentType) {
        return new String[]{"device", "resource"};
    }

    public static Player createPlayer(String locator) throws IOException, MediaException {
        if (locator == null) throw new IllegalArgumentException();
        if (locator.startsWith("device://")) return new PlayerImpl(null, "audio/x-tone-seq");
        if (locator.startsWith("resource:")) {
            String path = locator.substring("resource:".length());
            InputStream in = Emulator.get().getResourceAsStream(path);
            if (in == null) throw new MediaException("Recurso no encontrado: " + path);
            return createPlayer(in, guessType(path));
        }
        throw new MediaException("Localizador no soportado: " + locator);
    }

    public static Player createPlayer(InputStream stream, String type) throws IOException, MediaException {
        if (stream == null) throw new IllegalArgumentException();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = stream.read(buf)) > 0) bos.write(buf, 0, n);
        byte[] data = bos.toByteArray();
        if (type == null || type.length() == 0) type = sniff(data);
        AudioBackend backend = null;
        try {
            backend = Emulator.get().platform.createAudio(data, type);
        } catch (Throwable t) {
            System.err.println("[jemu] Audio no disponible (" + type + "): " + t);
        }
        return new PlayerImpl(backend, type);
    }

    public static void playTone(int note, int duration, int volume) throws MediaException {
        if (note < 0 || note > 127 || duration <= 0) throw new IllegalArgumentException();
    }

    public static TimeBase getSystemTimeBase() {
        return new TimeBase() {
            public long getTime() {
                return System.currentTimeMillis() * 1000;
            }
        };
    }

    private static String guessType(String path) {
        String p = path.toLowerCase();
        if (p.endsWith(".mid") || p.endsWith(".midi")) return "audio/midi";
        if (p.endsWith(".wav")) return "audio/x-wav";
        if (p.endsWith(".mp3")) return "audio/mpeg";
        if (p.endsWith(".amr")) return "audio/amr";
        return null;
    }

    static String sniff(byte[] d) {
        if (d.length >= 4) {
            if (d[0] == 'M' && d[1] == 'T' && d[2] == 'h' && d[3] == 'd') return "audio/midi";
            if (d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F') return "audio/x-wav";
            if (d[0] == '#' && d[1] == '!' && d[2] == 'A' && d[3] == 'M') return "audio/amr";
            if ((d[0] == 'I' && d[1] == 'D' && d[2] == '3') || ((d[0] & 0xFF) == 0xFF && (d[1] & 0xE0) == 0xE0)) {
                return "audio/mpeg";
            }
        }
        return "application/octet-stream";
    }
}

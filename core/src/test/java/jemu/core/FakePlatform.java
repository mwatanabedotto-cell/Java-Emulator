package jemu.core;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

import javax.imageio.ImageIO;

/** Plataforma de pruebas: sin ventana, fuente monoespaciada de bloques 6x10. */
public class FakePlatform implements Platform {
    public final File storage;
    public final AtomicInteger frames = new AtomicInteger();
    public volatile int[] lastFrame;
    public volatile Throwable exitError;
    public volatile boolean exited;
    public volatile String nextTextInput;

    public FakePlatform(File storage) {
        this.storage = storage;
    }

    @Override
    public DecodedImage decodeImage(byte[] data, int offset, int length) throws IOException {
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(data, offset, length));
        if (img == null) throw new IOException("bad image");
        int w = img.getWidth(), h = img.getHeight();
        return new DecodedImage(w, h, img.getRGB(0, 0, w, h, null, 0, w));
    }

    @Override
    public FontBackend createFont(int face, int style, int size) {
        return new FontBackend() {
            public int getHeight() { return 10; }

            public int getAscent() { return 8; }

            public int charsWidth(char[] c, int off, int len) { return 6 * len; }

            public GlyphRun render(String s) {
                int w = Math.max(1, 6 * s.length());
                byte[] a = new byte[w * 10];
                for (int i = 0; i < s.length(); i++) {
                    if (s.charAt(i) == ' ') continue;
                    for (int y = 1; y < 9; y++) for (int x = 1; x < 5; x++) a[y * w + i * 6 + x] = (byte) 255;
                }
                return new GlyphRun(w, 10, a);
            }
        };
    }

    @Override
    public void present(int[] pixels, int width, int height) {
        lastFrame = pixels.clone();
        frames.incrementAndGet();
    }

    @Override
    public void requestTextInput(String title, String text, int maxSize, int constraints, TextInputCallback cb) {
        cb.onTextInput(nextTextInput);
    }

    @Override
    public AudioBackend createAudio(byte[] data, String contentType) {
        return null;
    }

    @Override
    public File getStorageDir() {
        return storage;
    }

    @Override
    public boolean platformRequest(String url) {
        return false;
    }

    @Override
    public void vibrate(int durationMs) {
    }

    @Override
    public void midletExited(Throwable error) {
        exitError = error;
        exited = true;
    }
}

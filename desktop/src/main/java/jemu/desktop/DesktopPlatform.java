package jemu.desktop;

import java.awt.Desktop;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.net.URI;

import javax.imageio.ImageIO;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;

import jemu.core.AudioBackend;
import jemu.core.DecodedImage;
import jemu.core.FontBackend;
import jemu.core.Platform;
import jemu.core.TextInputCallback;

final class DesktopPlatform implements Platform {
    private final EmulatorWindow window;
    private final int screenWidth;
    private final boolean antialias;

    DesktopPlatform(EmulatorWindow window, int screenWidth, boolean antialias) {
        this.window = window;
        this.screenWidth = screenWidth;
        this.antialias = antialias;
    }

    @Override
    public DecodedImage decodeImage(byte[] data, int offset, int length) throws IOException {
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(data, offset, length));
        if (img == null) throw new IOException("Formato de imagen desconocido");
        int w = img.getWidth(), h = img.getHeight();
        return new DecodedImage(w, h, img.getRGB(0, 0, w, h, null, 0, w));
    }

    @Override
    public FontBackend createFont(int face, int style, int size) {
        return new AwtFontBackend(face, style, size, screenWidth, antialias);
    }

    @Override
    public void present(int[] pixels, int width, int height) {
        window.present(pixels, width, height);
    }

    @Override
    public void requestTextInput(String title, String text, int maxSize, int constraints, TextInputCallback cb) {
        SwingUtilities.invokeLater(() -> {
            String result;
            String prompt = (title != null ? title : "Texto") + " (máx. " + maxSize + " caracteres)";
            if ((constraints & 0x10000) != 0) { // PASSWORD
                JPasswordField pf = new JPasswordField(text, 20);
                int ok = JOptionPane.showConfirmDialog(window.frame(), pf, prompt, JOptionPane.OK_CANCEL_OPTION);
                result = ok == JOptionPane.OK_OPTION ? new String(pf.getPassword()) : null;
            } else {
                result = (String) JOptionPane.showInputDialog(window.frame(), prompt, "Entrada de texto",
                        JOptionPane.PLAIN_MESSAGE, null, null, text);
            }
            window.releaseAllKeys();
            cb.onTextInput(result);
        });
    }

    @Override
    public AudioBackend createAudio(byte[] data, String contentType) {
        return window.isSoundEnabled() ? DesktopAudio.create(data, contentType) : null;
    }

    @Override
    public File getStorageDir() {
        File dir = new File(System.getProperty("user.home"), ".jemu");
        dir.mkdirs();
        return dir;
    }

    @Override
    public boolean platformRequest(String url) {
        try {
            if (Desktop.isDesktopSupported() && (url.startsWith("http://") || url.startsWith("https://"))) {
                Desktop.getDesktop().browse(new URI(url));
                return true;
            }
        } catch (Exception e) {
            System.err.println("[jemu] platformRequest: " + e);
        }
        return false;
    }

    @Override
    public void vibrate(int durationMs) {
        window.shake(durationMs);
    }

    @Override
    public void midletExited(Throwable error) {
        window.onMidletExited(error);
    }
}

package jemu.desktop;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import jemu.core.FontBackend;

/** Rasteriza texto con Java2D y devuelve una máscara de cobertura. */
final class AwtFontBackend implements FontBackend {
    private final Font font;
    private final FontMetrics metrics;
    private final boolean antialias;

    AwtFontBackend(int face, int style, int size, int screenWidth, boolean antialias) {
        this.antialias = antialias;
        String family = face == 32 ? Font.MONOSPACED : Font.SANS_SERIF;
        int awtStyle = ((style & 1) != 0 ? Font.BOLD : 0) | ((style & 2) != 0 ? Font.ITALIC : 0);
        this.font = new Font(family, awtStyle, pixelSize(size, screenWidth));
        BufferedImage tmp = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = tmp.createGraphics();
        hints(g);
        g.setFont(font);
        this.metrics = g.getFontMetrics();
        g.dispose();
    }

    /** Tamaños parecidos a los de los teléfonos reales según la resolución. */
    static int pixelSize(int size, int screenWidth) {
        int small, medium, large;
        if (screenWidth <= 128) {
            small = 9; medium = 11; large = 13;
        } else if (screenWidth <= 176) {
            small = 11; medium = 12; large = 15;
        } else if (screenWidth <= 240) {
            small = 12; medium = 14; large = 17;
        } else {
            small = 14; medium = 17; large = 21;
        }
        return size == 8 ? small : size == 16 ? large : medium;
    }

    private void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, antialias
                ? RenderingHints.VALUE_TEXT_ANTIALIAS_ON : RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
    }

    @Override
    public int getHeight() {
        return metrics.getHeight();
    }

    @Override
    public int getAscent() {
        return metrics.getAscent();
    }

    @Override
    public int charsWidth(char[] chars, int offset, int length) {
        return metrics.charsWidth(chars, offset, length);
    }

    @Override
    public synchronized GlyphRun render(String text) {
        int w = Math.max(1, metrics.stringWidth(text) + (font.isItalic() ? 2 : 0));
        int h = Math.max(1, metrics.getHeight());
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        hints(g);
        g.setFont(font);
        g.setColor(java.awt.Color.WHITE);
        g.drawString(text, 0, metrics.getAscent());
        g.dispose();
        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        byte[] alpha = new byte[w * h];
        for (int i = 0; i < px.length; i++) alpha[i] = (byte) (px[i] >>> 24);
        return new GlyphRun(w, h, alpha);
    }
}

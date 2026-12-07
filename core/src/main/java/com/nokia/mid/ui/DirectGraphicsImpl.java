package com.nokia.mid.ui;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.LcduiAccess;

final class DirectGraphicsImpl implements DirectGraphics {
    private static final int[] TRANSFORMS = buildTable();
    private final Graphics g;

    DirectGraphicsImpl(Graphics g) {
        this.g = g;
    }

    /**
     * Traduce las manipulaciones Nokia (volteos + rotación antihoraria) a Sprite.TRANS_*:
     * se aplican a una imagen de prueba 2x3 y se busca la transformación MIDP equivalente.
     */
    private static int[] buildTable() {
        int[] table = new int[16];
        int[] probe = {1, 2, 3, 4, 5, 6}; // 2 de ancho x 3 de alto
        for (int m = 0; m < 16; m++) {
            boolean fh = (m & 1) != 0, fv = (m & 2) != 0;
            int rot = (m >> 2) * 90;
            int w = 2, h = 3;
            int[] p = probe.clone();
            if (fh) p = LcduiAccess.transformRegion(p, w, 0, 0, w, h, 2);
            if (fv) p = LcduiAccess.transformRegion(p, w, 0, 0, w, h, 1);
            for (int r = 0; r < rot; r += 90) { // 90º antihorario = TRANS_ROT270
                p = LcduiAccess.transformRegion(p, w, 0, 0, w, h, 6);
                int t = w; w = h; h = t;
            }
            for (int t = 0; t < 8; t++) {
                int[] q = LcduiAccess.transformRegion(probe, 2, 0, 0, 2, 3, t);
                if (java.util.Arrays.equals(p, q)) {
                    table[m] = t;
                    break;
                }
            }
        }
        return table;
    }

    static int toTransform(int manipulation) {
        int m = 0;
        if ((manipulation & FLIP_HORIZONTAL) != 0) m |= 1;
        if ((manipulation & FLIP_VERTICAL) != 0) m |= 2;
        int rot = manipulation & ~(FLIP_HORIZONTAL | FLIP_VERTICAL);
        rot = ((rot % 360) + 360) % 360;
        m |= (rot / 90) << 2;
        return TRANSFORMS[m];
    }

    public void setARGBColor(int argbColor) {
        LcduiAccess.setARGBColor(g, argbColor);
    }

    public void drawImage(Image img, int x, int y, int anchor, int manipulation) {
        if (img == null) throw new NullPointerException();
        g.drawRegion(img, 0, 0, img.getWidth(), img.getHeight(), toTransform(manipulation), x, y, anchor);
    }

    public void drawTriangle(int x1, int y1, int x2, int y2, int x3, int y3, int argbColor) {
        drawPolygon(new int[]{x1, x2, x3}, 0, new int[]{y1, y2, y3}, 0, 3, argbColor);
    }

    public void fillTriangle(int x1, int y1, int x2, int y2, int x3, int y3, int argbColor) {
        fillPolygon(new int[]{x1, x2, x3}, 0, new int[]{y1, y2, y3}, 0, 3, argbColor);
    }

    public void drawPolygon(int[] xs, int xOff, int[] ys, int yOff, int n, int argbColor) {
        int saved = LcduiAccess.getARGBColor(g);
        LcduiAccess.setARGBColor(g, argbColor);
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            g.drawLine(xs[xOff + i], ys[yOff + i], xs[xOff + j], ys[yOff + j]);
        }
        LcduiAccess.setARGBColor(g, saved);
    }

    public void fillPolygon(int[] xs, int xOff, int[] ys, int yOff, int n, int argbColor) {
        int saved = LcduiAccess.getARGBColor(g);
        LcduiAccess.setARGBColor(g, argbColor);
        LcduiAccess.fillPolygon(g, xs, xOff, ys, yOff, n);
        LcduiAccess.setARGBColor(g, saved);
    }

    public void drawPixels(int[] pixels, boolean transparency, int offset, int scanlength, int x, int y, int width,
                           int height, int manipulation, int format) {
        if (width <= 0 || height <= 0) return;
        int[] argb = new int[width * height];
        for (int j = 0; j < height; j++) {
            for (int i = 0; i < width; i++) {
                int p = pixels[offset + j * scanlength + i];
                argb[j * width + i] = (format == TYPE_INT_8888_ARGB && transparency) ? p : (p | 0xFF000000);
            }
        }
        drawArgb(argb, x, y, width, height, manipulation);
    }

    public void drawPixels(short[] pixels, boolean transparency, int offset, int scanlength, int x, int y,
                           int width, int height, int manipulation, int format) {
        if (width <= 0 || height <= 0) return;
        int[] argb = new int[width * height];
        for (int j = 0; j < height; j++) {
            for (int i = 0; i < width; i++) {
                argb[j * width + i] = shortToArgb(pixels[offset + j * scanlength + i] & 0xFFFF, format, transparency);
            }
        }
        drawArgb(argb, x, y, width, height, manipulation);
    }

    public void drawPixels(byte[] pixels, byte[] transparencyMask, int offset, int scanlength, int x, int y,
                           int width, int height, int manipulation, int format) {
        if (width <= 0 || height <= 0) return;
        int[] argb = new int[width * height];
        for (int j = 0; j < height; j++) {
            for (int i = 0; i < width; i++) {
                int bit = offset * 8 + j * scanlength * 8 + i; // TYPE_BYTE_1_GRAY: 1 bit por píxel
                boolean on = (pixels[bit >> 3] >> (7 - (bit & 7)) & 1) != 0;
                boolean opaque = transparencyMask == null || (transparencyMask[bit >> 3] >> (7 - (bit & 7)) & 1) != 0;
                argb[j * width + i] = opaque ? (on ? 0xFF000000 : 0xFFFFFFFF) : 0;
            }
        }
        drawArgb(argb, x, y, width, height, manipulation);
    }

    private static int shortToArgb(int p, int format, boolean transparency) {
        int a, r, gr, b;
        switch (format) {
            case TYPE_USHORT_4444_ARGB:
                a = ((p >> 12) & 0xF) * 17; r = ((p >> 8) & 0xF) * 17; gr = ((p >> 4) & 0xF) * 17; b = (p & 0xF) * 17;
                break;
            case TYPE_USHORT_565_RGB:
                a = 255; r = ((p >> 11) & 0x1F) * 255 / 31; gr = ((p >> 5) & 0x3F) * 255 / 63; b = (p & 0x1F) * 255 / 31;
                break;
            case TYPE_USHORT_555_RGB:
            case TYPE_USHORT_1555_ARGB:
                a = format == TYPE_USHORT_1555_ARGB ? ((p >> 15) != 0 ? 255 : 0) : 255;
                r = ((p >> 10) & 0x1F) * 255 / 31; gr = ((p >> 5) & 0x1F) * 255 / 31; b = (p & 0x1F) * 255 / 31;
                break;
            default: // 444 RGB
                a = 255; r = ((p >> 8) & 0xF) * 17; gr = ((p >> 4) & 0xF) * 17; b = (p & 0xF) * 17;
                break;
        }
        if (!transparency) a = 255;
        return (a << 24) | (r << 16) | (gr << 8) | b;
    }

    private void drawArgb(int[] argb, int x, int y, int w, int h, int manipulation) {
        Image img = Image.createRGBImage(argb, w, h, true);
        g.drawRegion(img, 0, 0, w, h, toTransform(manipulation), x, y, Graphics.TOP | Graphics.LEFT);
    }

    public void getPixels(int[] pixels, int offset, int scanlength, int x, int y, int width, int height, int format) {
        int[] buf = LcduiAccess.graphicsBuffer(g);
        int bw = LcduiAccess.graphicsBufferWidth(g);
        x += g.getTranslateX();
        y += g.getTranslateY();
        for (int j = 0; j < height; j++) {
            for (int i = 0; i < width; i++) {
                pixels[offset + j * scanlength + i] = buf[(y + j) * bw + x + i];
            }
        }
    }

    public void getPixels(byte[] pixels, byte[] transparencyMask, int offset, int scanlength, int x, int y,
                          int width, int height, int format) {
        throw new IllegalArgumentException("Formato no soportado");
    }

    public void getPixels(short[] pixels, int offset, int scanlength, int x, int y, int width, int height,
                          int format) {
        int[] tmp = new int[width * height];
        getPixels(tmp, 0, width, x, y, width, height, TYPE_INT_8888_ARGB);
        for (int j = 0; j < height; j++) {
            for (int i = 0; i < width; i++) {
                int p = tmp[j * width + i];
                int a = p >>> 24, r = (p >> 16) & 0xFF, gr = (p >> 8) & 0xFF, b = p & 0xFF;
                int s;
                if (format == TYPE_USHORT_565_RGB) s = ((r >> 3) << 11) | ((gr >> 2) << 5) | (b >> 3);
                else if (format == TYPE_USHORT_444_RGB) s = ((r >> 4) << 8) | ((gr >> 4) << 4) | (b >> 4);
                else s = ((a >> 4) << 12) | ((r >> 4) << 8) | ((gr >> 4) << 4) | (b >> 4);
                pixels[offset + j * scanlength + i] = (short) s;
            }
        }
    }

    public int getNativePixelFormat() {
        return TYPE_INT_8888_ARGB;
    }

    public int getAlphaComponent() {
        return LcduiAccess.getARGBColor(g) >>> 24;
    }
}

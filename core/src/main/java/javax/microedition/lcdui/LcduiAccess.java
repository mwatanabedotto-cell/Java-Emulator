package javax.microedition.lcdui;

import jemu.core.Emulator;

/** Puente interno entre el runtime del emulador y los detalles privados de lcdui. No usar desde juegos. */
public final class LcduiAccess {
    private LcduiAccess() {
    }

    public static Display createDisplay(Emulator emu) {
        return new Display(emu);
    }

    public static void shutdown(Display d) {
        d.shutdown();
    }

    public static void keyEvent(Display d, int type, int keyCode) {
        d.keyEvent(type, keyCode);
    }

    public static void pointerEvent(Display d, int type, int x, int y) {
        d.pointerEvent(type, x, y);
    }

    public static void repaintAll(Display d) {
        d.requestFullRepaint();
    }

    public static int[] framebuffer(Display d) {
        return d.fb;
    }

    // ---- GameCanvas ----

    public static void flushGameCanvas(Canvas c, Image buffer, int x, int y, int w, int h) {
        Display d = Displayable.display();
        if (d != null) d.flushGameCanvas(c, buffer, x, y, w, h);
    }

    public static int getKeyStates(Canvas c) {
        int s = c.keyStatesCurrent | c.keyStatesLatched;
        c.keyStatesLatched = 0;
        return s;
    }

    public static void setSuppressKeyEvents(Canvas c, boolean suppress) {
        c.suppressGameKeys = suppress;
    }

    // ---- acceso a píxeles (Sprite, APIs de fabricantes) ----

    public static int[] imageData(Image img) {
        return img.data;
    }

    public static int[] graphicsBuffer(Graphics g) {
        return g.buf;
    }

    public static int graphicsBufferWidth(Graphics g) {
        return g.bw;
    }

    public static int graphicsBufferHeight(Graphics g) {
        return g.bh;
    }

    public static void setARGBColor(Graphics g, int argb) {
        g.setARGBColor(argb);
    }

    public static int getARGBColor(Graphics g) {
        return g.getARGBColor();
    }

    /** Polígono relleno con coordenadas relativas a la traslación actual. */
    public static void fillPolygon(Graphics g, int[] xs, int xOff, int[] ys, int yOff, int n) {
        int[] ax = new int[n], ay = new int[n];
        for (int i = 0; i < n; i++) {
            ax[i] = xs[xOff + i] + g.getTranslateX();
            ay[i] = ys[yOff + i] + g.getTranslateY();
        }
        g.fillPolygonAbs(ax, ay, n);
    }

    public static int[] transformRegion(int[] src, int srcW, int x, int y, int w, int h, int transform) {
        return Graphics.transformRegion(src, srcW, x, y, w, h, transform);
    }
}

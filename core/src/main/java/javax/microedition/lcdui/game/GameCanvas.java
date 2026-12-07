package javax.microedition.lcdui.game;

import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.LcduiAccess;

import jemu.core.Emulator;

public abstract class GameCanvas extends Canvas {
    public static final int UP_PRESSED = 1 << Canvas.UP;
    public static final int DOWN_PRESSED = 1 << Canvas.DOWN;
    public static final int LEFT_PRESSED = 1 << Canvas.LEFT;
    public static final int RIGHT_PRESSED = 1 << Canvas.RIGHT;
    public static final int FIRE_PRESSED = 1 << Canvas.FIRE;
    public static final int GAME_A_PRESSED = 1 << Canvas.GAME_A;
    public static final int GAME_B_PRESSED = 1 << Canvas.GAME_B;
    public static final int GAME_C_PRESSED = 1 << Canvas.GAME_C;
    public static final int GAME_D_PRESSED = 1 << Canvas.GAME_D;

    private final Image buffer;

    protected GameCanvas(boolean suppressKeyEvents) {
        LcduiAccess.setSuppressKeyEvents(this, suppressKeyEvents);
        Emulator e = Emulator.get();
        buffer = Image.createImage(e.screenWidth, e.screenHeight);
    }

    protected Graphics getGraphics() {
        return buffer.getGraphics();
    }

    public int getKeyStates() {
        return LcduiAccess.getKeyStates(this);
    }

    public void paint(Graphics g) {
        g.drawImage(buffer, 0, 0, Graphics.TOP | Graphics.LEFT);
    }

    public void flushGraphics(int x, int y, int width, int height) {
        if (width < 1 || height < 1) return;
        LcduiAccess.flushGameCanvas(this, buffer, x, y, width, height);
    }

    public void flushGraphics() {
        LcduiAccess.flushGameCanvas(this, buffer, 0, 0, buffer.getWidth(), buffer.getHeight());
    }
}

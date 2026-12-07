package javax.microedition.lcdui;

import jemu.core.Emulator;
import jemu.core.Keys;

public abstract class Canvas extends Displayable {
    public static final int UP = 1, DOWN = 6, LEFT = 2, RIGHT = 5, FIRE = 8;
    public static final int GAME_A = 9, GAME_B = 10, GAME_C = 11, GAME_D = 12;
    public static final int KEY_NUM0 = 48, KEY_NUM1 = 49, KEY_NUM2 = 50, KEY_NUM3 = 51, KEY_NUM4 = 52,
            KEY_NUM5 = 53, KEY_NUM6 = 54, KEY_NUM7 = 55, KEY_NUM8 = 56, KEY_NUM9 = 57;
    public static final int KEY_STAR = 42, KEY_POUND = 35;

    boolean fullScreen;
    // Estado de teclas para GameCanvas.getKeyStates()
    int keyStatesCurrent;
    int keyStatesLatched;
    boolean suppressGameKeys;

    protected Canvas() {
    }

    public boolean isDoubleBuffered() {
        return true;
    }

    public boolean hasPointerEvents() {
        return true;
    }

    public boolean hasPointerMotionEvents() {
        return true;
    }

    public boolean hasRepeatEvents() {
        return true;
    }

    public int getKeyCode(int gameAction) {
        switch (gameAction) {
            case UP: return Keys.UP;
            case DOWN: return Keys.DOWN;
            case LEFT: return Keys.LEFT;
            case RIGHT: return Keys.RIGHT;
            case FIRE: return Keys.FIRE;
            case GAME_A: return KEY_NUM1;
            case GAME_B: return KEY_NUM3;
            case GAME_C: return KEY_NUM7;
            case GAME_D: return KEY_NUM9;
            default: throw new IllegalArgumentException();
        }
    }

    public String getKeyName(int keyCode) {
        switch (keyCode) {
            case Keys.UP: return "Up";
            case Keys.DOWN: return "Down";
            case Keys.LEFT: return "Left";
            case Keys.RIGHT: return "Right";
            case Keys.FIRE: return "Select";
            case Keys.SOFT_LEFT: return "Soft1";
            case Keys.SOFT_RIGHT: return "Soft2";
            case Keys.CLEAR: return "Clear";
            case KEY_STAR: return "*";
            case KEY_POUND: return "#";
            default:
                if (keyCode >= KEY_NUM0 && keyCode <= KEY_NUM9) return String.valueOf((char) keyCode);
                if (keyCode > 0) return String.valueOf((char) keyCode);
                return "Key" + keyCode;
        }
    }

    public int getGameAction(int keyCode) {
        return gameActionOf(keyCode);
    }

    static int gameActionOf(int keyCode) {
        switch (keyCode) {
            case Keys.UP: case KEY_NUM2: return UP;
            case Keys.DOWN: case KEY_NUM8: return DOWN;
            case Keys.LEFT: case KEY_NUM4: return LEFT;
            case Keys.RIGHT: case KEY_NUM6: return RIGHT;
            case Keys.FIRE: case KEY_NUM5: return FIRE;
            case KEY_NUM1: return GAME_A;
            case KEY_NUM3: return GAME_B;
            case KEY_NUM7: return GAME_C;
            case KEY_NUM9: return GAME_D;
            default: return 0;
        }
    }

    public void setFullScreenMode(boolean mode) {
        if (fullScreen == mode) return;
        fullScreen = mode;
        final Display d = display();
        if (d != null && d.current == this) {
            final int w = getWidth(), h = getHeight();
            Emulator.get().getEvents().post(new Runnable() {
                public void run() {
                    sizeChanged(w, h);
                    d.requestFullRepaint();
                }
            });
        }
    }

    protected void keyPressed(int keyCode) {
    }

    protected void keyRepeated(int keyCode) {
    }

    protected void keyReleased(int keyCode) {
    }

    protected void pointerPressed(int x, int y) {
    }

    protected void pointerReleased(int x, int y) {
    }

    protected void pointerDragged(int x, int y) {
    }

    public final void repaint(int x, int y, int width, int height) {
        Display d = display();
        if (d != null && d.current == this) d.requestCanvasRepaint(x, y, width, height);
    }

    public final void repaint() {
        repaint(0, 0, getWidth(), getHeight());
    }

    public final void serviceRepaints() {
        Display d = display();
        if (d != null && d.current == this && d.alive) Emulator.get().getEvents().serviceRepaints();
    }

    protected void showNotify() {
    }

    protected void hideNotify() {
    }

    protected abstract void paint(Graphics g);

    @Override
    protected void sizeChanged(int w, int h) {
    }

    // ------------------------------------------------------------ interno

    @Override
    void showNotifyInternal() {
        showNotify();
    }

    @Override
    void hideNotifyInternal() {
        keyStatesCurrent = 0;
        hideNotify();
    }

    @Override
    boolean hasSoftBar() {
        return !fullScreen;
    }

    @Override
    void keyEventInternal(int type, int keyCode) {
        int action = gameActionOf(keyCode);
        int bit = action != 0 ? 1 << action : 0;
        if (type == 0) { // pulsada
            keyStatesCurrent |= bit;
            keyStatesLatched |= bit;
        } else if (type == 1) {
            keyStatesCurrent &= ~bit;
        }
        if (suppressGameKeys && action != 0) return;
        switch (type) {
            case 0: keyPressed(keyCode); break;
            case 1: keyReleased(keyCode); break;
            default: keyRepeated(keyCode); break;
        }
    }

    @Override
    void pointerEventInternal(int type, int x, int y) {
        switch (type) {
            case 0: pointerPressed(x, y); break;
            case 1: pointerReleased(x, y); break;
            default: pointerDragged(x, y); break;
        }
    }
}

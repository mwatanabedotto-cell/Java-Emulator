package javax.microedition.lcdui;

public class Gauge extends Item {
    public static final int INDEFINITE = -1;
    public static final int CONTINUOUS_IDLE = 0, INCREMENTAL_IDLE = 1, CONTINUOUS_RUNNING = 2, INCREMENTAL_UPDATING = 3;

    private final boolean interactive;
    private int maxValue;
    private int value;

    public Gauge(String label, boolean interactive, int maxValue, int initialValue) {
        super(label);
        this.interactive = interactive;
        if (maxValue <= 0 && !(maxValue == INDEFINITE && !interactive)) throw new IllegalArgumentException();
        this.maxValue = maxValue;
        setValue(initialValue);
    }

    public void setValue(int v) {
        if (maxValue == INDEFINITE) value = v;
        else value = Math.max(0, Math.min(maxValue, v));
        repaintOwner();
    }

    public int getValue() {
        return value;
    }

    public void setMaxValue(int maxValue) {
        this.maxValue = maxValue;
        if (maxValue != INDEFINITE && value > maxValue) value = maxValue;
        repaintOwner();
    }

    public int getMaxValue() {
        return maxValue;
    }

    public boolean isInteractive() {
        return interactive;
    }

    @Override
    int contentHeight(int w) {
        return 14;
    }

    @Override
    void paintContent(Graphics g, int x, int y, int w, boolean focused) {
        paintBar(g, x, y + 1, w, focused);
    }

    void paintBar(Graphics g, int x, int y, int w, boolean focused) {
        int h = 11;
        g.setColor(0xFFFFFF);
        g.fillRect(x, y, w, h);
        g.setColor(focused ? Display.C_HL_BG : Display.C_BORDER);
        g.drawRect(x, y, w - 1, h - 1);
        g.setColor(Display.C_HL_BG);
        if (maxValue == INDEFINITE) {
            int phase = (int) (System.currentTimeMillis() / 100 % 8);
            for (int sx = x + 2 + phase * 2 - 16; sx < x + w - 2; sx += 16) {
                int a = Math.max(sx, x + 2), b = Math.min(sx + 8, x + w - 2);
                if (b > a) g.fillRect(a, y + 2, b - a, h - 4);
            }
        } else {
            int fw = (w - 4) * value / maxValue;
            g.fillRect(x + 2, y + 2, fw, h - 4);
        }
    }

    @Override
    boolean isFocusable() {
        return interactive || super.isFocusable();
    }

    @Override
    boolean keyEvent(int keyCode, int gameAction) {
        if (!interactive) return false;
        if (gameAction == Canvas.LEFT || gameAction == Canvas.RIGHT) {
            setValue(value + (gameAction == Canvas.LEFT ? -1 : 1));
            fireStateChanged();
            return true;
        }
        return false;
    }
}

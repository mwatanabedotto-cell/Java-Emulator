package javax.microedition.lcdui;

public abstract class CustomItem extends Item {
    protected static final int TRAVERSE_HORIZONTAL = 1, TRAVERSE_VERTICAL = 2, KEY_PRESS = 4, KEY_RELEASE = 8,
            KEY_REPEAT = 0x10, POINTER_PRESS = 0x20, POINTER_RELEASE = 0x40, POINTER_DRAG = 0x80, NONE = 0;

    private final int[] visRect = new int[4];
    private boolean traversedIn;

    protected CustomItem(String label) {
        super(label);
    }

    public int getGameAction(int keyCode) {
        return Canvas.gameActionOf(keyCode);
    }

    protected final int getInteractionModes() {
        return TRAVERSE_HORIZONTAL | TRAVERSE_VERTICAL | KEY_PRESS | KEY_RELEASE | KEY_REPEAT
                | POINTER_PRESS | POINTER_RELEASE | POINTER_DRAG;
    }

    protected abstract int getMinContentWidth();

    protected abstract int getMinContentHeight();

    protected abstract int getPrefContentWidth(int height);

    protected abstract int getPrefContentHeight(int width);

    protected void sizeChanged(int w, int h) {
    }

    protected final void invalidate() {
        repaintOwner();
    }

    protected abstract void paint(Graphics g, int w, int h);

    protected final void repaint() {
        repaintOwner();
    }

    protected final void repaint(int x, int y, int w, int h) {
        repaintOwner();
    }

    protected boolean traverse(int dir, int viewportWidth, int viewportHeight, int[] visRect_inout) {
        return false;
    }

    protected void traverseOut() {
    }

    protected void keyPressed(int keyCode) {
    }

    protected void keyReleased(int keyCode) {
    }

    protected void keyRepeated(int keyCode) {
    }

    protected void pointerPressed(int x, int y) {
    }

    protected void pointerReleased(int x, int y) {
    }

    protected void pointerDragged(int x, int y) {
    }

    protected void showNotify() {
    }

    protected void hideNotify() {
    }

    // ------------------------------------------------------------ interno

    private int contentW(int w) {
        return Math.min(w, Math.max(getMinContentWidth(), getPrefContentWidth(-1)));
    }

    @Override
    int contentHeight(int w) {
        return Math.max(getMinContentHeight(), getPrefContentHeight(contentW(w)));
    }

    @Override
    void paintContent(Graphics g, int x, int y, int w, boolean focused) {
        int cw = contentW(w), ch = contentHeight(w);
        int cx = g.getClipX(), cy = g.getClipY(), cwid = g.getClipWidth(), chei = g.getClipHeight();
        g.translate(x, y);
        g.clipRect(0, 0, cw, ch);
        try {
            paint(g, cw, ch);
        } finally {
            g.translate(-x, -y);
            g.setClip(cx, cy, cwid, chei);
        }
    }

    @Override
    boolean isFocusable() {
        return true;
    }

    @Override
    boolean keyEvent(int keyCode, int gameAction) {
        if (gameAction == Canvas.UP || gameAction == Canvas.DOWN || gameAction == Canvas.LEFT || gameAction == Canvas.RIGHT) {
            Display d = Displayable.display();
            int dir = gameAction;
            boolean stay = traverse(dir, d != null ? d.width : 0, d != null ? d.height : 0, visRect);
            if (stay) {
                traversedIn = true;
                repaintOwner();
                return true;
            }
            if (traversedIn) traverseOut();
            traversedIn = false;
            if (gameAction == Canvas.UP || gameAction == Canvas.DOWN) return false;
        }
        keyPressed(keyCode);
        repaintOwner();
        return true;
    }

    @Override
    void activate() {
        keyPressed(-5);
        keyReleased(-5);
        repaintOwner();
    }
}

package javax.microedition.lcdui;

import java.util.Vector;

public abstract class Item {
    public static final int LAYOUT_DEFAULT = 0, LAYOUT_LEFT = 1, LAYOUT_RIGHT = 2, LAYOUT_CENTER = 3,
            LAYOUT_TOP = 0x10, LAYOUT_BOTTOM = 0x20, LAYOUT_VCENTER = 0x30,
            LAYOUT_NEWLINE_BEFORE = 0x100, LAYOUT_NEWLINE_AFTER = 0x200,
            LAYOUT_SHRINK = 0x400, LAYOUT_EXPAND = 0x800, LAYOUT_VSHRINK = 0x1000, LAYOUT_VEXPAND = 0x2000,
            LAYOUT_2 = 0x4000;
    public static final int PLAIN = 0, HYPERLINK = 1, BUTTON = 2;

    String label;
    int layout;
    final Vector<Command> commands = new Vector<>();
    ItemCommandListener commandListener;
    Command defaultCommand;
    Screen owner;
    int prefW = -1, prefH = -1;

    Item(String label) {
        this.label = label;
    }

    public void setLabel(String label) {
        this.label = label;
        repaintOwner();
    }

    public String getLabel() {
        return label;
    }

    public int getLayout() {
        return layout;
    }

    public void setLayout(int layout) {
        this.layout = layout;
        repaintOwner();
    }

    public void addCommand(Command cmd) {
        if (cmd == null) throw new NullPointerException();
        if (!commands.contains(cmd)) commands.addElement(cmd);
        repaintOwner();
    }

    public void removeCommand(Command cmd) {
        commands.removeElement(cmd);
        if (cmd == defaultCommand) defaultCommand = null;
        repaintOwner();
    }

    public void setItemCommandListener(ItemCommandListener l) {
        commandListener = l;
    }

    public int getPreferredWidth() {
        return prefW >= 0 ? prefW : getMinimumWidth();
    }

    public int getPreferredHeight() {
        return prefH >= 0 ? prefH : getMinimumHeight();
    }

    public void setPreferredSize(int width, int height) {
        if (width < -1 || height < -1) throw new IllegalArgumentException();
        prefW = width;
        prefH = height;
    }

    public int getMinimumWidth() {
        Display d = Displayable.display();
        return d == null ? 0 : d.width - 6;
    }

    public int getMinimumHeight() {
        Display d = Displayable.display();
        return d == null ? 0 : totalHeight(d.width - 6);
    }

    public void setDefaultCommand(Command cmd) {
        defaultCommand = cmd;
        if (cmd != null) addCommand(cmd);
    }

    public void notifyStateChanged() {
        fireStateChanged();
    }

    // ------------------------------------------------------------ interno

    abstract int contentHeight(int w);

    abstract void paintContent(Graphics g, int x, int y, int w, boolean focused);

    int labelHeight(int w) {
        if (label == null || label.length() == 0) return 0;
        Font f = Screen.labelFont();
        return Screen.wrap(f, label, w).size() * f.getHeight();
    }

    int totalHeight(int w) {
        return labelHeight(w) + contentHeight(w);
    }

    void paint(Graphics g, int x, int y, int w, boolean focused) {
        int lh = labelHeight(w);
        if (lh > 0) {
            g.setColor(Display.C_FG);
            Screen.drawLines(g, Screen.labelFont(), Screen.wrap(Screen.labelFont(), label, w), x, y, w, false);
        }
        paintContent(g, x, y + lh, w, focused);
        if (focused && drawsFocusBorder()) {
            g.setColor(Display.C_HL_BG);
            g.drawRect(x - 2, y - 1, w + 3, totalHeight(w) + 1);
        }
    }

    boolean drawsFocusBorder() {
        return true;
    }

    boolean isFocusable() {
        return !commands.isEmpty();
    }

    /** Teclas para el ítem enfocado; true si las consumió. */
    boolean keyEvent(int keyCode, int gameAction) {
        return false;
    }

    /** OK/Enter sobre el ítem. */
    void activate() {
        Command c = defaultCommand != null ? defaultCommand : (commands.size() == 1 ? commands.elementAt(0) : null);
        if (c != null && commandListener != null) commandListener.commandAction(c, this);
    }

    void repaintOwner() {
        if (owner != null) owner.repaintScreen();
    }

    void fireStateChanged() {
        if (owner instanceof Form) {
            ItemStateListener l = ((Form) owner).stateListener;
            if (l != null) l.itemStateChanged(this);
        }
    }

    static int alignX(int layout, int x, int w, int contentW) {
        switch (layout & 3) {
            case LAYOUT_CENTER: return x + (w - contentW) / 2;
            case LAYOUT_RIGHT: return x + w - contentW;
            default: return x;
        }
    }
}

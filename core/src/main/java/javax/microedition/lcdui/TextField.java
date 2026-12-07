package javax.microedition.lcdui;

import jemu.core.Emulator;
import jemu.core.TextInputCallback;

public class TextField extends Item {
    public static final int ANY = 0, EMAILADDR = 1, NUMERIC = 2, PHONENUMBER = 3, URL = 4, DECIMAL = 5;
    public static final int PASSWORD = 0x10000, UNEDITABLE = 0x20000, SENSITIVE = 0x40000,
            NON_PREDICTIVE = 0x80000, INITIAL_CAPS_WORD = 0x100000, INITIAL_CAPS_SENTENCE = 0x200000;
    public static final int CONSTRAINT_MASK = 0xFFFF;

    private String text;
    private int maxSize;
    private int constraints;

    public TextField(String label, String text, int maxSize, int constraints) {
        super(label);
        if (maxSize <= 0) throw new IllegalArgumentException();
        this.maxSize = maxSize;
        this.constraints = constraints;
        setString(text);
    }

    static String mask(String s) {
        StringBuffer b = new StringBuffer();
        for (int i = 0; i < s.length(); i++) b.append('*');
        return b.toString();
    }

    public String getString() {
        return text;
    }

    public void setString(String t) {
        if (t == null) t = "";
        if (t.length() > maxSize) throw new IllegalArgumentException("Texto demasiado largo");
        text = t;
        repaintOwner();
    }

    public int getChars(char[] data) {
        text.getChars(0, text.length(), data, 0);
        return text.length();
    }

    public void setChars(char[] data, int offset, int length) {
        setString(data == null ? "" : new String(data, offset, length));
    }

    public void insert(String src, int position) {
        position = Math.max(0, Math.min(position, text.length()));
        setString(text.substring(0, position) + src + text.substring(position));
    }

    public void insert(char[] data, int offset, int length, int position) {
        insert(new String(data, offset, length), position);
    }

    public void delete(int offset, int length) {
        setString(text.substring(0, offset) + text.substring(offset + length));
    }

    public int getMaxSize() {
        return maxSize;
    }

    public int setMaxSize(int maxSize) {
        if (maxSize <= 0) throw new IllegalArgumentException();
        this.maxSize = maxSize;
        if (text.length() > maxSize) text = text.substring(0, maxSize);
        return maxSize;
    }

    public int size() {
        return text.length();
    }

    public int getCaretPosition() {
        return text.length();
    }

    public void setConstraints(int c) {
        constraints = c;
    }

    public int getConstraints() {
        return constraints;
    }

    public void setInitialInputMode(String characterSubset) {
    }

    @Override
    int contentHeight(int w) {
        return Font.getDefaultFont().getHeight() + 6;
    }

    @Override
    void paintContent(Graphics g, int x, int y, int w, boolean focused) {
        int h = contentHeight(w);
        g.setColor(0xFFFFFF);
        g.fillRect(x, y, w, h - 1);
        g.setColor(focused ? Display.C_HL_BG : Display.C_BORDER);
        g.drawRect(x, y, w - 1, h - 2);
        g.setColor((constraints & UNEDITABLE) != 0 ? Display.C_BORDER : Display.C_FG);
        g.setFont(Font.getDefaultFont());
        int cx = g.getClipX(), cy = g.getClipY(), cw = g.getClipWidth(), ch = g.getClipHeight();
        g.clipRect(x + 2, y, w - 4, h);
        g.drawString((constraints & PASSWORD) != 0 ? mask(text) : text, x + 3, y + 2, Graphics.TOP | Graphics.LEFT);
        g.setClip(cx, cy, cw, ch);
    }

    @Override
    boolean drawsFocusBorder() {
        return false;
    }

    @Override
    boolean isFocusable() {
        return true;
    }

    @Override
    void activate() {
        if ((constraints & UNEDITABLE) != 0) {
            super.activate();
            return;
        }
        final Emulator emu = Emulator.get();
        emu.platform.requestTextInput(label, text, maxSize, constraints, new TextInputCallback() {
            public void onTextInput(final String result) {
                if (result == null) return;
                emu.getEvents().post(new Runnable() {
                    public void run() {
                        setString(result.length() > maxSize ? result.substring(0, maxSize) : result);
                        fireStateChanged();
                    }
                });
            }
        });
    }
}

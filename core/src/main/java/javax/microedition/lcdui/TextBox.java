package javax.microedition.lcdui;

import java.util.Vector;

import jemu.core.Emulator;
import jemu.core.TextInputCallback;

public class TextBox extends Screen {
    private String text;
    private int maxSize;
    private int constraints;

    public TextBox(String title, String text, int maxSize, int constraints) {
        if (maxSize <= 0) throw new IllegalArgumentException();
        this.title = title;
        this.maxSize = maxSize;
        this.constraints = constraints;
        setString(text);
    }

    public String getString() { return text; }

    public void setString(String t) {
        if (t == null) t = "";
        if (t.length() > maxSize) throw new IllegalArgumentException("Texto demasiado largo");
        text = t;
        repaintScreen();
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

    public int getMaxSize() { return maxSize; }

    public int setMaxSize(int maxSize) {
        if (maxSize <= 0) throw new IllegalArgumentException();
        this.maxSize = maxSize;
        if (text.length() > maxSize) text = text.substring(0, maxSize);
        return maxSize;
    }

    public int size() { return text.length(); }

    public int getCaretPosition() { return text.length(); }

    public void setConstraints(int c) { constraints = c; }

    public int getConstraints() { return constraints; }

    public void setInitialInputMode(String characterSubset) {
    }

    @Override
    void paintContent(Graphics g, int w, int h) {
        Font f = uiFont();
        g.setColor(Display.C_HL_BG);
        g.drawRect(2, 2, w - 5, h - 5);
        String shown = (constraints & TextField.PASSWORD) != 0 ? TextField.mask(text) : text;
        Vector<String> lines = wrap(f, shown, w - 12);
        g.setColor(Display.C_FG);
        drawLines(g, f, lines, 6, 5, w - 12, false);
        g.setColor(Display.C_BORDER);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_ITALIC, Font.SIZE_SMALL));
        g.drawString("OK / Enter: editar", w - 6, h - 5, Graphics.BOTTOM | Graphics.RIGHT);
    }

    @Override
    void handleKey(int keyCode, int gameAction) {
        if (gameAction == Canvas.FIRE) edit();
    }

    @Override
    void handlePointer(int x, int y) {
        edit();
    }

    private void edit() {
        if ((constraints & TextField.UNEDITABLE) != 0) return;
        final Emulator emu = Emulator.get();
        emu.platform.requestTextInput(title, text, maxSize, constraints, new TextInputCallback() {
            public void onTextInput(final String result) {
                if (result == null) return;
                emu.getEvents().post(new Runnable() {
                    public void run() {
                        setString(result.length() > maxSize ? result.substring(0, maxSize) : result);
                    }
                });
            }
        });
    }
}

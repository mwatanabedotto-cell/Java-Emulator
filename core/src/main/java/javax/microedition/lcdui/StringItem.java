package javax.microedition.lcdui;

import java.util.Vector;

public class StringItem extends Item {
    private String text;
    private int appearance;
    private Font font;

    public StringItem(String label, String text) {
        this(label, text, PLAIN);
    }

    public StringItem(String label, String text, int appearanceMode) {
        super(label);
        this.text = text;
        this.appearance = appearanceMode;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
        repaintOwner();
    }

    public int getAppearanceMode() {
        return appearance;
    }

    public void setFont(Font font) {
        this.font = font;
        repaintOwner();
    }

    public Font getFont() {
        return font != null ? font : Font.getDefaultFont();
    }

    @Override
    int contentHeight(int w) {
        if (text == null || text.length() == 0) return 0;
        int h = Screen.wrap(getFont(), text, w - (appearance == BUTTON ? 8 : 0)).size() * getFont().getHeight();
        return appearance == BUTTON ? h + 6 : h;
    }

    @Override
    void paintContent(Graphics g, int x, int y, int w, boolean focused) {
        if (text == null || text.length() == 0) return;
        Font f = getFont();
        if (appearance == BUTTON) {
            Vector<String> lines = Screen.wrap(f, text, w - 8);
            int bw = 0;
            for (String s : lines) bw = Math.max(bw, f.stringWidth(s));
            bw += 10;
            int bx = alignX(layout, x, w, bw);
            int bh = contentHeight(w);
            g.setColor(focused ? Display.C_HL_BG : 0xE0E0E0);
            g.fillRoundRect(bx, y, bw, bh - 1, 6, 6);
            g.setColor(focused ? Display.C_HL_FG : Display.C_FG);
            g.drawRoundRect(bx, y, bw, bh - 1, 6, 6);
            Screen.drawLines(g, f, lines, bx + 5, y + 3, bw - 10, false);
            return;
        }
        g.setColor(appearance == HYPERLINK ? 0x0033CC : Display.C_FG);
        Screen.drawLines(g, f, Screen.wrap(f, text, w), x, y, w, (layout & 3) == LAYOUT_CENTER);
    }

    @Override
    boolean drawsFocusBorder() {
        return appearance != BUTTON;
    }
}

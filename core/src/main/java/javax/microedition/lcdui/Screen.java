package javax.microedition.lcdui;

import java.util.Vector;

public abstract class Screen extends Displayable {
    Screen() {
    }

    /** Dibuja el contenido; g ya está trasladado y recortado al área de contenido. */
    abstract void paintContent(Graphics g, int w, int h);

    void handleKey(int keyCode, int gameAction) {
    }

    void handlePointer(int x, int y) {
    }

    @Override
    void keyEventInternal(int type, int keyCode) {
        if (type == 1) return; // soltar: no se usa en la interfaz de alto nivel
        handleKey(keyCode, Canvas.gameActionOf(keyCode));
    }

    @Override
    void pointerEventInternal(int type, int x, int y) {
        if (type == 0) handlePointer(x, y);
    }

    static Font uiFont() {
        return Font.getDefaultFont();
    }

    static Font labelFont() {
        return Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM);
    }

    /** Parte un texto en líneas que caben en 'width' píxeles. */
    static Vector<String> wrap(Font f, String text, int width) {
        Vector<String> lines = new Vector<>();
        if (text == null) return lines;
        width = Math.max(width, f.charWidth('W'));
        String[] paras = text.split("\n", -1);
        for (String p : paras) {
            if (p.length() == 0) {
                lines.addElement("");
                continue;
            }
            int start = 0;
            while (start < p.length()) {
                int end = start;
                int lastSpace = -1;
                while (end < p.length() && f.substringWidth(p, start, end - start + 1) <= width) {
                    if (p.charAt(end) == ' ') lastSpace = end;
                    end++;
                }
                if (end == p.length()) {
                    lines.addElement(p.substring(start));
                    break;
                }
                if (end == start) end = start + 1; // carácter más ancho que la línea
                else if (lastSpace > start) end = lastSpace + 1;
                lines.addElement(p.substring(start, end).trim());
                start = end;
            }
        }
        return lines;
    }

    static void drawLines(Graphics g, Font f, Vector<String> lines, int x, int y, int w, boolean center) {
        g.setFont(f);
        for (int i = 0; i < lines.size(); i++) {
            if (center) g.drawString(lines.elementAt(i), x + w / 2, y, Graphics.TOP | Graphics.HCENTER);
            else g.drawString(lines.elementAt(i), x, y, Graphics.TOP | Graphics.LEFT);
            y += f.getHeight();
        }
    }
}

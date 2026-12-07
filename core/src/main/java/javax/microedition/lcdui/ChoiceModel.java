package javax.microedition.lcdui;

import java.util.Vector;

/** Lógica común de List y ChoiceGroup. */
final class ChoiceModel {
    final int type;
    final Vector<String> strings = new Vector<>();
    final Vector<Image> images = new Vector<>();
    final Vector<Font> fonts = new Vector<>();
    final Vector<Boolean> selected = new Vector<>();
    int fitPolicy;
    int focus;

    ChoiceModel(int type) {
        this.type = type;
    }

    private void check(int i) {
        if (i < 0 || i >= strings.size()) throw new IndexOutOfBoundsException();
    }

    int size() {
        return strings.size();
    }

    int append(String s, Image img) {
        insert(strings.size(), s, img);
        return strings.size() - 1;
    }

    void insert(int i, String s, Image img) {
        if (s == null) throw new NullPointerException();
        if (i < 0 || i > strings.size()) throw new IndexOutOfBoundsException();
        strings.insertElementAt(s, i);
        images.insertElementAt(img, i);
        fonts.insertElementAt(null, i);
        selected.insertElementAt(Boolean.FALSE, i);
        if (type != Choice.MULTIPLE && strings.size() == 1) selected.setElementAt(Boolean.TRUE, 0);
        if (focus >= i && strings.size() > 1) focus++;
    }

    void delete(int i) {
        check(i);
        boolean wasSel = selected.elementAt(i);
        strings.removeElementAt(i);
        images.removeElementAt(i);
        fonts.removeElementAt(i);
        selected.removeElementAt(i);
        if (type != Choice.MULTIPLE && wasSel && strings.size() > 0) {
            selected.setElementAt(Boolean.TRUE, Math.min(i, strings.size() - 1));
        }
        if (focus >= strings.size()) focus = Math.max(0, strings.size() - 1);
    }

    void deleteAll() {
        strings.removeAllElements();
        images.removeAllElements();
        fonts.removeAllElements();
        selected.removeAllElements();
        focus = 0;
    }

    void set(int i, String s, Image img) {
        check(i);
        if (s == null) throw new NullPointerException();
        strings.setElementAt(s, i);
        images.setElementAt(img, i);
    }

    String getString(int i) {
        check(i);
        return strings.elementAt(i);
    }

    Image getImage(int i) {
        check(i);
        return images.elementAt(i);
    }

    boolean isSelected(int i) {
        check(i);
        return selected.elementAt(i);
    }

    int getSelectedIndex() {
        if (type == Choice.MULTIPLE) return -1;
        for (int i = 0; i < selected.size(); i++) if (selected.elementAt(i)) return i;
        return -1;
    }

    int getSelectedFlags(boolean[] out) {
        if (out.length < strings.size()) throw new IllegalArgumentException();
        int n = 0;
        for (int i = 0; i < out.length; i++) {
            out[i] = i < selected.size() && selected.elementAt(i);
            if (out[i]) n++;
        }
        return n;
    }

    void setSelectedIndex(int i, boolean sel) {
        check(i);
        if (type == Choice.MULTIPLE) {
            selected.setElementAt(sel, i);
        } else if (sel) {
            for (int k = 0; k < selected.size(); k++) selected.setElementAt(k == i, k);
            focus = i;
        }
    }

    void setSelectedFlags(boolean[] flags) {
        if (flags.length < strings.size()) throw new IllegalArgumentException();
        if (type == Choice.MULTIPLE) {
            for (int i = 0; i < strings.size(); i++) selected.setElementAt(flags[i], i);
        } else {
            int first = 0;
            for (int i = 0; i < strings.size(); i++) {
                if (flags[i]) {
                    first = i;
                    break;
                }
            }
            if (strings.size() > 0) setSelectedIndex(first, true);
        }
    }

    Font getFont(int i) {
        check(i);
        Font f = fonts.elementAt(i);
        return f != null ? f : Font.getDefaultFont();
    }

    void setFont(int i, Font f) {
        check(i);
        fonts.setElementAt(f, i);
    }

    int rowHeight(int i) {
        int h = getFont(i).getHeight();
        Image img = images.elementAt(i);
        if (img != null) h = Math.max(h, img.getHeight());
        return h + 4;
    }

    /** Dibuja el elemento i en una fila de ancho w. */
    void paintRow(Graphics g, int i, int x, int y, int w, boolean focused) {
        int rh = rowHeight(i);
        if (focused) {
            g.setColor(Display.C_HL_BG);
            g.fillRect(x, y, w, rh);
        }
        int fg = focused ? Display.C_HL_FG : Display.C_FG;
        Font f = getFont(i);
        int cx = x + 3;
        int box = Math.max(7, f.getHeight() - 6);
        int by = y + (rh - box) / 2;
        g.setColor(fg);
        if (type == Choice.EXCLUSIVE) {
            g.drawArc(cx, by, box, box, 0, 360);
            if (selected.elementAt(i)) g.fillArc(cx + 2, by + 2, box - 3, box - 3, 0, 360);
            cx += box + 5;
        } else if (type == Choice.MULTIPLE) {
            g.drawRect(cx, by, box, box);
            if (selected.elementAt(i)) {
                g.drawLine(cx + 2, by + box / 2, cx + box / 2, by + box - 2);
                g.drawLine(cx + box / 2, by + box - 2, cx + box - 2, by + 2);
            }
            cx += box + 5;
        }
        Image img = images.elementAt(i);
        if (img != null) {
            g.drawImage(img, cx, y + rh / 2, Graphics.LEFT | Graphics.VCENTER);
            cx += img.getWidth() + 3;
        }
        g.setColor(fg);
        g.setFont(f);
        g.drawString(strings.elementAt(i), cx, y + (rh - f.getHeight()) / 2, Graphics.TOP | Graphics.LEFT);
    }

    /** Acción al pulsar OK sobre el elemento enfocado. Devuelve true si cambió la selección. */
    boolean activateFocused() {
        if (strings.isEmpty()) return false;
        if (type == Choice.MULTIPLE) {
            selected.setElementAt(!selected.elementAt(focus), focus);
            return true;
        }
        if (type == Choice.POPUP) { // ciclo simple entre opciones
            int next = (getSelectedIndex() + 1) % strings.size();
            setSelectedIndex(next, true);
            return true;
        }
        boolean changed = !selected.elementAt(focus);
        setSelectedIndex(focus, true);
        return changed;
    }
}

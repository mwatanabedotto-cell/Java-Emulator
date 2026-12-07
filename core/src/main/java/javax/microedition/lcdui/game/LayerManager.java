package javax.microedition.lcdui.game;

import java.util.Vector;

import javax.microedition.lcdui.Graphics;

public class LayerManager {
    private final Vector<Layer> layers = new Vector<>();
    private int vx, vy, vw = Integer.MAX_VALUE, vh = Integer.MAX_VALUE;

    public LayerManager() {
    }

    public void append(Layer l) {
        if (l == null) throw new NullPointerException();
        layers.removeElement(l);
        layers.addElement(l);
    }

    public void insert(Layer l, int index) {
        if (l == null) throw new NullPointerException();
        int old = layers.indexOf(l);
        if (old >= 0) {
            layers.removeElementAt(old);
            if (old < index) index--;
        }
        if (index < 0 || index > layers.size()) throw new IndexOutOfBoundsException();
        layers.insertElementAt(l, index);
    }

    public Layer getLayerAt(int index) {
        return layers.elementAt(index);
    }

    public int getSize() {
        return layers.size();
    }

    public void remove(Layer l) {
        if (l == null) throw new NullPointerException();
        layers.removeElement(l);
    }

    public void paint(Graphics g, int x, int y) {
        int cx = g.getClipX(), cy = g.getClipY(), cw = g.getClipWidth(), ch = g.getClipHeight();
        g.clipRect(x, y, vw, vh);
        g.translate(x - vx, y - vy);
        try {
            for (int i = layers.size() - 1; i >= 0; i--) {
                Layer l = layers.elementAt(i);
                if (l.visible) l.paint(g);
            }
        } finally {
            g.translate(vx - x, vy - y);
            g.setClip(cx, cy, cw, ch);
        }
    }

    public void setViewWindow(int x, int y, int width, int height) {
        if (width < 0 || height < 0) throw new IllegalArgumentException();
        vx = x;
        vy = y;
        vw = width;
        vh = height;
    }
}

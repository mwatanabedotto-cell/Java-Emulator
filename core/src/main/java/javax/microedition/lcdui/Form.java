package javax.microedition.lcdui;

import java.util.Vector;

public class Form extends Screen {
    final Vector<Item> items = new Vector<>();
    ItemStateListener stateListener;
    private int focus = -1;
    private int scroll;

    public Form(String title) {
        this.title = title;
    }

    public Form(String title, Item[] items) {
        this(title);
        if (items != null) for (Item it : items) append(it);
    }

    public int append(Item item) {
        if (item.owner != null) throw new IllegalStateException("El ítem ya pertenece a otra pantalla");
        item.owner = this;
        items.addElement(item);
        if (focus < 0 && item.isFocusable()) focus = items.size() - 1;
        repaintScreen();
        return items.size() - 1;
    }

    public int append(String str) {
        return append(new StringItem(null, str));
    }

    public int append(Image img) {
        return append(new ImageItem(null, img, ImageItem.LAYOUT_DEFAULT, null));
    }

    public void insert(int itemNum, Item item) {
        if (itemNum < 0 || itemNum > items.size()) throw new IndexOutOfBoundsException();
        if (item.owner != null) throw new IllegalStateException();
        item.owner = this;
        items.insertElementAt(item, itemNum);
        if (focus >= itemNum) focus++;
        if (focus < 0) focus = nextFocusable(0, 1);
        repaintScreen();
    }

    public void delete(int itemNum) {
        Item it = items.elementAt(itemNum);
        it.owner = null;
        items.removeElementAt(itemNum);
        if (focus == itemNum) focus = nextFocusable(Math.min(itemNum, items.size() - 1), 1);
        else if (focus > itemNum) focus--;
        repaintScreen();
    }

    public void deleteAll() {
        for (Item it : items) it.owner = null;
        items.removeAllElements();
        focus = -1;
        scroll = 0;
        repaintScreen();
    }

    public void set(int itemNum, Item item) {
        if (item.owner != null) throw new IllegalStateException();
        items.elementAt(itemNum).owner = null;
        item.owner = this;
        items.setElementAt(item, itemNum);
        if (focus < 0 || !items.elementAt(focus).isFocusable()) focus = nextFocusable(0, 1);
        repaintScreen();
    }

    public Item get(int itemNum) {
        return items.elementAt(itemNum);
    }

    public void setItemStateListener(ItemStateListener l) {
        stateListener = l;
    }

    public int size() {
        return items.size();
    }

    // ------------------------------------------------------------ interno

    Item focusedItem() {
        return focus >= 0 && focus < items.size() ? items.elementAt(focus) : null;
    }

    void focusItem(Item item) {
        int i = items.indexOf(item);
        if (i >= 0) {
            focus = i;
            repaintScreen();
        }
    }

    @Override
    Vector<Command> visibleCommands() {
        Vector<Command> v = super.visibleCommands();
        Item it = focusedItem();
        if (it != null) {
            for (Command c : it.commands) if (!v.contains(c)) v.addElement(c);
        }
        return v;
    }

    Item itemOwningCommand(Command c) {
        Item it = focusedItem();
        if (it != null && it.commands.contains(c) && !commands.contains(c)) return it;
        return null;
    }

    private int nextFocusable(int from, int dir) {
        for (int i = from; i >= 0 && i < items.size(); i += dir) {
            if (items.elementAt(i).isFocusable()) return i;
        }
        return -1;
    }

    private int[] layout(int w) {
        int[] tops = new int[items.size() + 1];
        int y = 2;
        for (int i = 0; i < items.size(); i++) {
            tops[i] = y;
            y += items.elementAt(i).totalHeight(w - 6) + 3;
        }
        tops[items.size()] = y;
        return tops;
    }

    private void ensureVisible(int[] tops, int i, int viewH) {
        if (i < 0) return;
        int top = tops[i], bottom = tops[i + 1] - 3;
        if (top < scroll) scroll = top;
        else if (bottom > scroll + viewH) scroll = Math.min(top, bottom - viewH);
    }

    @Override
    void paintContent(Graphics g, int w, int h) {
        int[] tops = layout(w);
        int maxScroll = Math.max(0, tops[items.size()] - h);
        if (scroll > maxScroll) scroll = maxScroll;
        for (int i = 0; i < items.size(); i++) {
            int y = tops[i] - scroll;
            int ih = tops[i + 1] - tops[i];
            if (y + ih < 0 || y > h) continue;
            items.elementAt(i).paint(g, 3, y, w - 6, i == focus);
        }
        if (maxScroll > 0) { // barra de desplazamiento
            int bh = Math.max(10, h * h / tops[items.size()]);
            int by = (h - bh) * scroll / maxScroll;
            g.setColor(Display.C_BORDER);
            g.fillRect(w - 3, by, 2, bh);
        }
    }

    @Override
    void handleKey(int keyCode, int gameAction) {
        Display d = display();
        if (d == null) return;
        int w = d.width, viewH = d.contentHeight(this);
        Item it = focusedItem();
        if (it != null && it.keyEvent(keyCode, gameAction)) {
            repaintScreen();
            return;
        }
        int[] tops = layout(w);
        int step = Math.max(uiFont().getHeight() * 2, viewH / 3);
        int maxScroll = Math.max(0, tops[items.size()] - viewH);
        if (gameAction == Canvas.DOWN) {
            int next = nextFocusable(focus + 1, 1);
            if (next >= 0 && tops[next] < scroll + viewH + step) {
                focus = next;
                ensureVisible(tops, next, viewH);
            } else {
                scroll = Math.min(maxScroll, scroll + step);
            }
            repaintScreen();
        } else if (gameAction == Canvas.UP) {
            int prev = focus > 0 ? nextFocusable(focus - 1, -1) : -1;
            if (prev >= 0 && tops[prev + 1] > scroll - step) {
                focus = prev;
                ensureVisible(tops, prev, viewH);
            } else {
                scroll = Math.max(0, scroll - step);
            }
            repaintScreen();
        } else if (gameAction == Canvas.FIRE && it != null) {
            it.activate();
            repaintScreen();
        }
    }

    @Override
    void handlePointer(int x, int y) {
        Display d = display();
        if (d == null) return;
        int[] tops = layout(d.width);
        int yy = y + scroll;
        for (int i = 0; i < items.size(); i++) {
            if (yy >= tops[i] && yy < tops[i + 1]) {
                if (!items.elementAt(i).isFocusable()) return;
                boolean was = focus == i;
                focus = i;
                repaintScreen();
                if (was) items.elementAt(i).activate();
                return;
            }
        }
    }
}

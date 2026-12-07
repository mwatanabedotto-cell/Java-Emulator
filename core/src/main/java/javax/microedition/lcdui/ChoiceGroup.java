package javax.microedition.lcdui;

public class ChoiceGroup extends Item implements Choice {
    private final ChoiceModel model;

    public ChoiceGroup(String label, int choiceType) {
        this(label, choiceType, new String[0], null);
    }

    public ChoiceGroup(String label, int choiceType, String[] stringElements, Image[] imageElements) {
        super(label);
        if (choiceType != EXCLUSIVE && choiceType != MULTIPLE && choiceType != POPUP) {
            throw new IllegalArgumentException("choiceType");
        }
        model = new ChoiceModel(choiceType);
        for (int i = 0; i < stringElements.length; i++) {
            model.append(stringElements[i], imageElements != null ? imageElements[i] : null);
        }
    }

    public int size() { return model.size(); }

    public String getString(int i) { return model.getString(i); }

    public Image getImage(int i) { return model.getImage(i); }

    public int append(String s, Image img) {
        int r = model.append(s, img);
        repaintOwner();
        return r;
    }

    public void insert(int i, String s, Image img) {
        model.insert(i, s, img);
        repaintOwner();
    }

    public void delete(int i) {
        model.delete(i);
        repaintOwner();
    }

    public void deleteAll() {
        model.deleteAll();
        repaintOwner();
    }

    public void set(int i, String s, Image img) {
        model.set(i, s, img);
        repaintOwner();
    }

    public boolean isSelected(int i) { return model.isSelected(i); }

    public int getSelectedIndex() { return model.getSelectedIndex(); }

    public int getSelectedFlags(boolean[] arr) { return model.getSelectedFlags(arr); }

    public void setSelectedIndex(int i, boolean sel) {
        model.setSelectedIndex(i, sel);
        repaintOwner();
    }

    public void setSelectedFlags(boolean[] flags) {
        model.setSelectedFlags(flags);
        repaintOwner();
    }

    public void setFitPolicy(int p) { model.fitPolicy = p; }

    public int getFitPolicy() { return model.fitPolicy; }

    public void setFont(int i, Font f) {
        model.setFont(i, f);
        repaintOwner();
    }

    public Font getFont(int i) { return model.getFont(i); }

    @Override
    int contentHeight(int w) {
        if (model.size() == 0) return 0;
        if (model.type == POPUP) return model.rowHeight(Math.max(0, model.getSelectedIndex()));
        int h = 0;
        for (int i = 0; i < model.size(); i++) h += model.rowHeight(i);
        return h;
    }

    @Override
    void paintContent(Graphics g, int x, int y, int w, boolean focused) {
        if (model.size() == 0) return;
        if (model.type == POPUP) {
            int sel = Math.max(0, model.getSelectedIndex());
            int rh = model.rowHeight(sel);
            g.setColor(focused ? Display.C_HL_BG : Display.C_BORDER);
            g.drawRect(x, y, w - 1, rh - 1);
            g.setColor(Display.C_FG);
            g.setFont(model.getFont(sel));
            g.drawString(model.getString(sel), x + 3, y + 2, Graphics.TOP | Graphics.LEFT);
            int ax = x + w - 12, ay = y + rh / 2 - 2;
            g.fillTriangle(ax, ay, ax + 8, ay, ax + 4, ay + 4);
            return;
        }
        int yy = y;
        for (int i = 0; i < model.size(); i++) {
            model.paintRow(g, i, x, yy, w, focused && i == model.focus);
            yy += model.rowHeight(i);
        }
    }

    @Override
    boolean drawsFocusBorder() {
        return false;
    }

    @Override
    boolean isFocusable() {
        return model.size() > 0 || super.isFocusable();
    }

    @Override
    boolean keyEvent(int keyCode, int gameAction) {
        if (model.type == POPUP) {
            if (gameAction == Canvas.LEFT || gameAction == Canvas.RIGHT) {
                int n = model.size();
                int sel = Math.max(0, model.getSelectedIndex());
                model.setSelectedIndex((sel + (gameAction == Canvas.LEFT ? n - 1 : 1)) % n, true);
                fireStateChanged();
                return true;
            }
            return false;
        }
        if (gameAction == Canvas.UP && model.focus > 0) {
            model.focus--;
            return true;
        }
        if (gameAction == Canvas.DOWN && model.focus < model.size() - 1) {
            model.focus++;
            return true;
        }
        return false;
    }

    @Override
    void activate() {
        if (model.activateFocused()) fireStateChanged();
        repaintOwner();
    }
}

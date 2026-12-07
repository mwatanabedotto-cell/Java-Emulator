package javax.microedition.lcdui;

public class List extends Screen implements Choice {
    public static final Command SELECT_COMMAND = new Command("", Command.SCREEN, 0);

    private final ChoiceModel model;
    private Command selectCommand = SELECT_COMMAND;
    private int scroll;

    public List(String title, int listType) {
        this(title, listType, new String[0], null);
    }

    public List(String title, int listType, String[] stringElements, Image[] imageElements) {
        if (listType != EXCLUSIVE && listType != MULTIPLE && listType != IMPLICIT) {
            throw new IllegalArgumentException("listType");
        }
        if (imageElements != null && imageElements.length != stringElements.length) {
            throw new IllegalArgumentException();
        }
        this.title = title;
        model = new ChoiceModel(listType);
        for (int i = 0; i < stringElements.length; i++) {
            model.append(stringElements[i], imageElements != null ? imageElements[i] : null);
        }
    }

    public int size() { return model.size(); }

    public String getString(int i) { return model.getString(i); }

    public Image getImage(int i) { return model.getImage(i); }

    public int append(String s, Image img) {
        int r = model.append(s, img);
        repaintScreen();
        return r;
    }

    public void insert(int i, String s, Image img) {
        model.insert(i, s, img);
        repaintScreen();
    }

    public void delete(int i) {
        model.delete(i);
        repaintScreen();
    }

    public void deleteAll() {
        model.deleteAll();
        scroll = 0;
        repaintScreen();
    }

    public void set(int i, String s, Image img) {
        model.set(i, s, img);
        repaintScreen();
    }

    public boolean isSelected(int i) { return model.isSelected(i); }

    public int getSelectedIndex() {
        return model.getSelectedIndex();
    }

    public int getSelectedFlags(boolean[] arr) { return model.getSelectedFlags(arr); }

    public void setSelectedIndex(int i, boolean sel) {
        model.setSelectedIndex(i, sel);
        if (model.type == IMPLICIT && sel) model.focus = i;
        repaintScreen();
    }

    public void setSelectedFlags(boolean[] flags) {
        model.setSelectedFlags(flags);
        repaintScreen();
    }

    public void setFitPolicy(int p) { model.fitPolicy = p; }

    public int getFitPolicy() { return model.fitPolicy; }

    public void setFont(int i, Font f) {
        model.setFont(i, f);
        repaintScreen();
    }

    public Font getFont(int i) { return model.getFont(i); }

    public void setSelectCommand(Command command) {
        if (model.type != IMPLICIT) return;
        if (command != null && command != SELECT_COMMAND) addCommand(command);
        selectCommand = command;
    }

    @Override
    public void removeCommand(Command cmd) {
        if (cmd == selectCommand) selectCommand = null;
        super.removeCommand(cmd);
    }

    @Override
    void paintContent(Graphics g, int w, int h) {
        int n = model.size();
        if (n == 0) return;
        // asegurar que el elemento enfocado se ve
        int top = 0;
        for (int i = 0; i < model.focus; i++) top += model.rowHeight(i);
        int fh = model.rowHeight(Math.min(model.focus, n - 1));
        if (top < scroll) scroll = top;
        if (top + fh > scroll + h) scroll = top + fh - h;
        int y = -scroll;
        for (int i = 0; i < n; i++) {
            int rh = model.rowHeight(i);
            if (y + rh > 0 && y < h) model.paintRow(g, i, 0, y, w, i == model.focus);
            y += rh;
        }
    }

    @Override
    void handleKey(int keyCode, int gameAction) {
        int n = model.size();
        if (n == 0) return;
        if (gameAction == Canvas.UP) {
            model.focus = (model.focus - 1 + n) % n;
            if (model.type == IMPLICIT) model.setSelectedIndex(model.focus, true);
            repaintScreen();
        } else if (gameAction == Canvas.DOWN) {
            model.focus = (model.focus + 1) % n;
            if (model.type == IMPLICIT) model.setSelectedIndex(model.focus, true);
            repaintScreen();
        } else if (gameAction == Canvas.FIRE) {
            activate();
        }
    }

    private void activate() {
        if (model.size() == 0) return;
        if (model.type == IMPLICIT) {
            model.setSelectedIndex(model.focus, true);
            repaintScreen();
            if (selectCommand != null && listener != null) listener.commandAction(selectCommand, this);
        } else {
            model.activateFocused();
            repaintScreen();
        }
    }

    @Override
    void handlePointer(int x, int y) {
        int yy = -scroll;
        for (int i = 0; i < model.size(); i++) {
            int rh = model.rowHeight(i);
            if (y >= yy && y < yy + rh) {
                boolean wasFocused = model.focus == i;
                model.focus = i;
                if (model.type == IMPLICIT) model.setSelectedIndex(i, true);
                repaintScreen();
                if (wasFocused || model.type != IMPLICIT) activate();
                return;
            }
            yy += rh;
        }
    }
}

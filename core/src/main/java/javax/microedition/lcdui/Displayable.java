package javax.microedition.lcdui;

import java.util.Vector;

import jemu.core.Emulator;

public abstract class Displayable {
    String title;
    Ticker ticker;
    final Vector<Command> commands = new Vector<>();
    CommandListener listener;

    Displayable() {
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String s) {
        title = s;
        repaintScreen();
    }

    public Ticker getTicker() {
        return ticker;
    }

    public void setTicker(Ticker ticker) {
        this.ticker = ticker;
        repaintScreen();
    }

    public boolean isShown() {
        Display d = display();
        return d != null && d.current == this && d.alive;
    }

    public void addCommand(Command cmd) {
        if (cmd == null) throw new NullPointerException();
        if (!commands.contains(cmd)) commands.addElement(cmd);
        repaintScreen();
    }

    public void removeCommand(Command cmd) {
        commands.removeElement(cmd);
        repaintScreen();
    }

    public void setCommandListener(CommandListener l) {
        listener = l;
    }

    public int getWidth() {
        Display d = display();
        return d == null ? 0 : d.width;
    }

    public int getHeight() {
        Display d = display();
        return d == null ? 0 : d.contentHeight(this);
    }

    protected void sizeChanged(int w, int h) {
    }

    // ------------------------------------------------------------ interno

    static Display display() {
        Emulator e = Emulator.getOrNull();
        return e == null ? null : e.getDisplay();
    }

    void repaintScreen() {
        Display d = display();
        if (d != null && d.current == this) d.requestFullRepaint();
    }

    /** Comandos que se muestran en las teclas de función (incluye los del ítem enfocado). */
    Vector<Command> visibleCommands() {
        return new Vector<>(commands);
    }

    /** Ejecuta un comando: devuelve false si nadie lo atendió. */
    boolean fireCommand(Command c) {
        if (listener != null) {
            listener.commandAction(c, this);
            return true;
        }
        return false;
    }

    void showNotifyInternal() {
    }

    void hideNotifyInternal() {
    }

    abstract void keyEventInternal(int type, int keyCode);

    abstract void pointerEventInternal(int type, int x, int y);

    /** ¿Se muestra la barra de teclas de función? */
    boolean hasSoftBar() {
        return true;
    }
}

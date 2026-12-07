package javax.microedition.lcdui;

import java.util.TimerTask;
import java.util.Vector;

import jemu.core.Emulator;

public class Alert extends Screen {
    public static final int FOREVER = -2;
    public static final Command DISMISS_COMMAND = new Command("Aceptar", Command.OK, 0);

    private String text;
    private Image image;
    private AlertType type;
    private int timeout;
    private Gauge indicator;
    Displayable next;
    private TimerTask task;

    public Alert(String title) {
        this(title, null, null, null);
    }

    public Alert(String title, String alertText, Image alertImage, AlertType alertType) {
        this.title = title;
        this.text = alertText;
        this.image = alertImage;
        this.type = alertType;
        this.timeout = getDefaultTimeout();
    }

    public int getDefaultTimeout() {
        return 2000;
    }

    public int getTimeout() {
        return timeout;
    }

    public void setTimeout(int time) {
        if (time <= 0 && time != FOREVER) throw new IllegalArgumentException();
        timeout = time;
    }

    public AlertType getType() {
        return type;
    }

    public void setType(AlertType type) {
        this.type = type;
    }

    public String getString() {
        return text;
    }

    public void setString(String str) {
        text = str;
        repaintScreen();
    }

    public Image getImage() {
        return image;
    }

    public void setImage(Image img) {
        image = img;
        repaintScreen();
    }

    public void setIndicator(Gauge indicator) {
        this.indicator = indicator;
        repaintScreen();
    }

    public Gauge getIndicator() {
        return indicator;
    }

    @Override
    public void addCommand(Command cmd) {
        if (cmd == DISMISS_COMMAND) return;
        super.addCommand(cmd);
    }

    @Override
    public void removeCommand(Command cmd) {
        if (cmd == DISMISS_COMMAND) return;
        super.removeCommand(cmd);
    }

    @Override
    Vector<Command> visibleCommands() {
        Vector<Command> v = super.visibleCommands();
        if (v.isEmpty()) v.addElement(DISMISS_COMMAND);
        return v;
    }

    @Override
    boolean fireCommand(Command c) {
        if (listener != null) listener.commandAction(c, this);
        else dismiss();
        return true;
    }

    void dismiss() {
        Display d = display();
        if (d != null && d.current == this && next != null) d.setCurrent(next);
    }

    @Override
    void showNotifyInternal() {
        if (timeout != FOREVER && commands.size() <= 1) {
            Display d = display();
            if (d == null) return;
            task = new TimerTask() {
                public void run() {
                    Emulator e = Emulator.getOrNull();
                    if (e == null) return;
                    e.getEvents().post(new Runnable() {
                        public void run() {
                            if (isShown()) fireCommand(commands.isEmpty() ? DISMISS_COMMAND : commands.elementAt(0));
                        }
                    });
                }
            };
            d.timer.schedule(task, timeout);
        }
    }

    @Override
    void hideNotifyInternal() {
        if (task != null) task.cancel();
        task = null;
    }

    @Override
    void handleKey(int keyCode, int gameAction) {
        if (gameAction == Canvas.FIRE) {
            Vector<Command> v = visibleCommands();
            fireCommand(v.elementAt(0));
        }
    }

    @Override
    void paintContent(Graphics g, int w, int h) {
        int y = 6;
        if (image != null) {
            g.drawImage(image, w / 2, y, Graphics.TOP | Graphics.HCENTER);
            y += image.getHeight() + 6;
        }
        if (text != null) {
            Font f = uiFont();
            Vector<String> lines = wrap(f, text, w - 8);
            g.setColor(Display.C_FG);
            drawLines(g, f, lines, 4, y, w - 8, true);
            y += lines.size() * f.getHeight() + 6;
        }
        if (indicator != null) {
            indicator.paintBar(g, 8, y, w - 16, false);
        }
    }
}

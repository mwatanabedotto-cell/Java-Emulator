package javax.microedition.lcdui;

import java.util.Timer;
import java.util.TimerTask;
import java.util.Vector;

import javax.microedition.midlet.MIDlet;

import jemu.core.Emulator;
import jemu.core.Keys;

/**
 * La pantalla del teléfono: mantiene el framebuffer, decide qué Displayable
 * se ve, dibuja la barra de teclas de función y reparte las teclas.
 */
public class Display {
    public static final int LIST_ELEMENT = 1, CHOICE_GROUP_ELEMENT = 2, ALERT = 3;
    public static final int COLOR_BACKGROUND = 0, COLOR_FOREGROUND = 1, COLOR_HIGHLIGHTED_BACKGROUND = 2,
            COLOR_HIGHLIGHTED_FOREGROUND = 3, COLOR_BORDER = 4, COLOR_HIGHLIGHTED_BORDER = 5;

    // Colores de la interfaz de alto nivel
    static final int C_BG = 0xFFFFFF, C_FG = 0x000000, C_HL_BG = 0x2B5797, C_HL_FG = 0xFFFFFF,
            C_BORDER = 0x808080, C_BAR_BG = 0x1E1E1E, C_BAR_FG = 0xFFFFFF, C_TITLE_BG = 0x2B5797,
            C_TICKER_BG = 0xFFF4C0;

    /** Entrada sintética "Menú" en la tecla de función izquierda cuando hay muchos comandos. */
    private static final Command MENU = new Command("Menú", Command.SCREEN, 0);

    final Emulator emu;
    final int width, height;
    final int[] fb;
    private final Graphics screenG;
    private final Graphics overlayG;
    volatile Displayable current;
    volatile boolean alive = true;
    final Timer timer = new Timer("jemu-lcdui-timer", true);

    private final Object dirtyLock = new Object();
    private boolean dirtyFull = true;
    private int dx1, dy1, dx2, dy2; // región sucia (exclusiva), vacía si dx1 >= dx2

    private boolean menuOpen;
    private Vector<Command> menuItems = new Vector<>();
    private int menuSel, menuTop, menuX, menuY, menuW, menuRowH, menuRows;

    private Command softLeft, softRight;
    private Vector<Command> softMenu = new Vector<>();
    private int softBarH = -1;
    private long tickerStart = System.currentTimeMillis();

    Display(Emulator emu) {
        this.emu = emu;
        this.width = emu.screenWidth;
        this.height = emu.screenHeight;
        this.fb = new int[width * height];
        java.util.Arrays.fill(fb, 0xFF000000);
        this.screenG = new Graphics(fb, width, height, null);
        this.overlayG = new Graphics(fb, width, height, null);
        emu.getEvents().setRepaintHandler(new Runnable() {
            public void run() {
                paintNow();
            }
        });
        timer.schedule(new TimerTask() {
            public void run() {
                Displayable d = current;
                if (d != null && d.ticker != null && !(d instanceof Canvas)) requestFullRepaint();
            }
        }, 150, 150);
    }

    public static Display getDisplay(MIDlet m) {
        if (m == null) throw new NullPointerException();
        return Emulator.get().getDisplay();
    }

    public int getColor(int colorSpecifier) {
        switch (colorSpecifier) {
            case COLOR_BACKGROUND: return C_BG;
            case COLOR_FOREGROUND: return C_FG;
            case COLOR_HIGHLIGHTED_BACKGROUND: return C_HL_BG;
            case COLOR_HIGHLIGHTED_FOREGROUND: return C_HL_FG;
            case COLOR_BORDER: return C_BORDER;
            case COLOR_HIGHLIGHTED_BORDER: return C_HL_BG;
            default: throw new IllegalArgumentException();
        }
    }

    public int getBorderStyle(boolean highlighted) {
        return highlighted ? Graphics.SOLID : Graphics.DOTTED;
    }

    public boolean isColor() {
        return true;
    }

    public int numColors() {
        return 1 << 24;
    }

    public int numAlphaLevels() {
        return 256;
    }

    public Displayable getCurrent() {
        return current;
    }

    public void setCurrent(Displayable next) {
        if (next == null) return;
        if (next instanceof Alert) {
            setCurrent((Alert) next, current);
            return;
        }
        setCurrentInternal(next);
    }

    public void setCurrent(Alert alert, Displayable nextDisplayable) {
        if (alert == null) throw new NullPointerException();
        if (nextDisplayable instanceof Alert) throw new IllegalArgumentException();
        alert.next = nextDisplayable;
        setCurrentInternal(alert);
    }

    public void setCurrentItem(Item item) {
        Screen owner = item.owner;
        if (owner == null || owner instanceof Alert) throw new IllegalStateException();
        if (owner instanceof Form) ((Form) owner).focusItem(item);
        setCurrent(owner);
    }

    public void callSerially(Runnable r) {
        if (r != null) emu.getEvents().post(r);
    }

    public boolean flashBacklight(int duration) {
        return true;
    }

    public boolean vibrate(int duration) {
        if (duration < 0) throw new IllegalArgumentException();
        emu.platform.vibrate(duration);
        return true;
    }

    public int getBestImageWidth(int imageType) {
        return width;
    }

    public int getBestImageHeight(int imageType) {
        return height / 2;
    }

    // ================================================================ interno

    private void setCurrentInternal(final Displayable next) {
        final Displayable old = current;
        if (old == next) {
            requestFullRepaint();
            return;
        }
        current = next;
        menuOpen = false;
        emu.getEvents().post(new Runnable() {
            public void run() {
                if (old != null) old.hideNotifyInternal();
                if (current == next) {
                    next.showNotifyInternal();
                    requestFullRepaint();
                }
            }
        });
        requestFullRepaint();
    }

    void shutdown() {
        alive = false;
        timer.cancel();
    }

    int softBarHeight() {
        if (softBarH < 0) softBarH = barFont().getHeight() + 4;
        return softBarH;
    }

    static Font barFont() {
        return Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
    }

    int titleHeight(Displayable d) {
        return d.title != null ? barFont().getHeight() + 4 : 0;
    }

    int tickerHeight(Displayable d) {
        return d.ticker != null ? Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL).getHeight() + 2 : 0;
    }

    int contentTop(Displayable d) {
        if (d instanceof Canvas) return 0;
        return titleHeight(d) + tickerHeight(d);
    }

    int contentHeight(Displayable d) {
        int h = height;
        if (d.hasSoftBar()) h -= softBarHeight();
        if (!(d instanceof Canvas)) h -= titleHeight(d) + tickerHeight(d);
        return h;
    }

    void requestFullRepaint() {
        synchronized (dirtyLock) {
            dirtyFull = true;
        }
        emu.getEvents().requestRepaint();
    }

    void requestCanvasRepaint(int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        synchronized (dirtyLock) {
            if (dx1 >= dx2) {
                dx1 = x;
                dy1 = y;
                dx2 = x + w;
                dy2 = y + h;
            } else {
                dx1 = Math.min(dx1, x);
                dy1 = Math.min(dy1, y);
                dx2 = Math.max(dx2, x + w);
                dy2 = Math.max(dy2, y + h);
            }
        }
        emu.getEvents().requestRepaint();
    }

    /** Repintado, siempre en el hilo de eventos. */
    void paintNow() {
        Displayable d = current;
        if (d == null || !alive) return;
        boolean full;
        int x1, y1, x2, y2;
        synchronized (dirtyLock) {
            full = dirtyFull;
            x1 = dx1;
            y1 = dy1;
            x2 = dx2;
            y2 = dy2;
            dirtyFull = false;
            dx1 = dx2 = dy1 = dy2 = 0;
        }
        if (d instanceof Canvas) {
            Canvas c = (Canvas) d;
            int ch = contentHeight(c);
            screenG.reset();
            if (full) {
                screenG.setClip(0, 0, width, ch);
            } else {
                if (x1 >= x2) return;
                screenG.setClip(0, 0, width, ch);
                screenG.clipRect(x1, y1, x2 - x1, y2 - y1);
            }
            c.paint(screenG);
            if (c.hasSoftBar()) paintSoftBar(overlayG, c);
        } else {
            paintScreen((Screen) d);
        }
        if (menuOpen) paintMenu(overlayG);
        present();
    }

    void present() {
        if (alive) emu.platform.present(fb, width, height);
    }

    /** GameCanvas.flushGraphics(): copia el búfer fuera de pantalla y lo muestra ya. */
    void flushGameCanvas(Canvas c, Image buffer, int x, int y, int w, int h) {
        if (!alive || current != c) return;
        int ch = contentHeight(c);
        int x1 = Math.max(0, x), y1 = Math.max(0, y);
        int x2 = Math.min(Math.min(width, buffer.width), x + w);
        int y2 = Math.min(Math.min(ch, buffer.height), y + h);
        for (int j = y1; j < y2; j++) {
            if (x1 < x2) System.arraycopy(buffer.data, j * buffer.width + x1, fb, j * width + x1, x2 - x1);
        }
        if (c.hasSoftBar()) paintSoftBar(overlayG, c);
        if (menuOpen) paintMenu(overlayG);
        present();
    }

    // ---------------------------------------------------------------- pantallas de alto nivel

    private void paintScreen(Screen s) {
        Graphics g = screenG;
        g.reset();
        int ch = contentHeight(s);
        int y = 0;
        Font bf = barFont();
        if (s.title != null) {
            int th = titleHeight(s);
            g.setColor(C_TITLE_BG);
            g.fillRect(0, 0, width, th);
            g.setColor(0xFFFFFF);
            g.setFont(bf);
            g.setClip(2, 0, width - 4, th);
            g.drawString(s.title, 3, 2, Graphics.TOP | Graphics.LEFT);
            g.setClip(0, 0, width, height);
            y += th;
        }
        if (s.ticker != null) {
            int tkh = tickerHeight(s);
            Font sf = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL);
            g.setColor(C_TICKER_BG);
            g.fillRect(0, y, width, tkh);
            String text = s.ticker.getString();
            int tw = sf.stringWidth(text) + width;
            int off = (int) ((System.currentTimeMillis() - tickerStart) / 30 % Math.max(1, tw));
            g.setColor(0x000000);
            g.setFont(sf);
            g.setClip(0, y, width, tkh);
            g.drawString(text, width - off, y + 1, Graphics.TOP | Graphics.LEFT);
            g.setClip(0, 0, width, height);
            y += tkh;
        }
        g.setColor(C_BG);
        g.fillRect(0, y, width, ch);
        g.setClip(0, y, width, ch);
        g.translate(0, y);
        g.setFont(null);
        g.setColor(C_FG);
        try {
            s.paintContent(g, width, ch);
        } finally {
            g.reset();
        }
        paintSoftBar(overlayG, s);
    }

    // ---------------------------------------------------------------- teclas de función

    private void computeSoftKeys(Displayable d) {
        Vector<Command> all = d.visibleCommands();
        // orden estable por prioridad (menor número = más importante)
        for (int i = 1; i < all.size(); i++) {
            Command c = all.elementAt(i);
            int j = i - 1;
            while (j >= 0 && all.elementAt(j).getPriority() > c.getPriority()) {
                all.setElementAt(all.elementAt(j), j + 1);
                j--;
            }
            all.setElementAt(c, j + 1);
        }
        softLeft = softRight = null;
        softMenu = new Vector<>();
        Command neg = null;
        for (int i = 0; i < all.size(); i++) {
            if (all.elementAt(i).isNegative()) {
                neg = all.elementAt(i);
                break;
            }
        }
        if (neg != null) {
            all.removeElement(neg);
            softRight = neg;
            if (all.size() == 1) softLeft = all.elementAt(0);
            else if (all.size() > 1) {
                softLeft = MENU;
                softMenu = all;
            }
        } else if (all.size() == 1) {
            softLeft = all.elementAt(0);
        } else if (all.size() == 2) {
            softLeft = all.elementAt(0);
            softRight = all.elementAt(1);
        } else if (all.size() > 2) {
            softLeft = all.elementAt(0);
            softRight = MENU;
            all.removeElementAt(0);
            softMenu = all;
        }
    }

    private void paintSoftBar(Graphics g, Displayable d) {
        computeSoftKeys(d);
        int bh = softBarHeight();
        int y = height - bh;
        g.reset();
        g.setColor(C_BAR_BG);
        g.fillRect(0, y, width, bh);
        g.setColor(C_BAR_FG);
        g.setFont(barFont());
        if (softLeft != null) g.drawString(softLeft.getLabel(), 3, y + 2, Graphics.TOP | Graphics.LEFT);
        if (softRight != null) g.drawString(softRight.getLabel(), width - 3, y + 2, Graphics.TOP | Graphics.RIGHT);
        if (menuOpen) {
            g.drawString("Cancelar", width - 3, y + 2, Graphics.TOP | Graphics.RIGHT);
        }
    }

    private void paintMenu(Graphics g) {
        g.reset();
        Font f = Font.getDefaultFont();
        menuRowH = f.getHeight() + 4;
        int maxRows = Math.max(1, (height - softBarHeight() - 8) / menuRowH);
        menuRows = Math.min(maxRows, menuItems.size());
        int w = 40;
        for (int i = 0; i < menuItems.size(); i++) {
            w = Math.max(w, f.stringWidth(menuItems.elementAt(i).getLabel()) + 14);
        }
        menuW = Math.min(w, width - 8);
        int h = menuRows * menuRowH + 4;
        menuX = 4;
        menuY = height - softBarHeight() - h - 2;
        if (menuSel < menuTop) menuTop = menuSel;
        if (menuSel >= menuTop + menuRows) menuTop = menuSel - menuRows + 1;
        g.setColor(C_BG);
        g.fillRect(menuX, menuY, menuW, h);
        g.setColor(C_BORDER);
        g.drawRect(menuX, menuY, menuW - 1, h - 1);
        g.setFont(f);
        for (int r = 0; r < menuRows; r++) {
            int i = menuTop + r;
            int ry = menuY + 2 + r * menuRowH;
            if (i == menuSel) {
                g.setColor(C_HL_BG);
                g.fillRect(menuX + 2, ry, menuW - 4, menuRowH);
                g.setColor(C_HL_FG);
            } else {
                g.setColor(C_FG);
            }
            g.setClip(menuX + 2, ry, menuW - 4, menuRowH);
            g.drawString(menuItems.elementAt(i).getLabel(), menuX + 6, ry + 2, Graphics.TOP | Graphics.LEFT);
            g.setClip(0, 0, width, height);
        }
    }

    private void openMenu(Vector<Command> items) {
        menuItems = items;
        menuSel = 0;
        menuTop = 0;
        menuOpen = true;
        requestFullRepaint();
    }

    private void closeMenu() {
        menuOpen = false;
        requestFullRepaint();
    }

    private void handleMenuKey(int code) {
        int action = Canvas.gameActionOf(code);
        if (code == Keys.SOFT_RIGHT || code == Keys.CLEAR) {
            closeMenu();
        } else if (action == Canvas.UP) {
            menuSel = (menuSel - 1 + menuItems.size()) % menuItems.size();
            requestFullRepaint();
        } else if (action == Canvas.DOWN) {
            menuSel = (menuSel + 1) % menuItems.size();
            requestFullRepaint();
        } else if (action == Canvas.FIRE || code == Keys.SOFT_LEFT) {
            Command c = menuItems.elementAt(menuSel);
            closeMenu();
            invokeCommand(current, c);
        }
    }

    /** Ejecuta un comando de un Displayable (o de su ítem enfocado). */
    void invokeCommand(Displayable d, Command c) {
        if (d == null || c == null) return;
        if (d instanceof Form) {
            Item it = ((Form) d).itemOwningCommand(c);
            if (it != null) {
                if (it.commandListener != null) it.commandListener.commandAction(c, it);
                return;
            }
        }
        d.fireCommand(c);
    }

    // ---------------------------------------------------------------- entrada

    void keyEvent(int type, int code) {
        if (!alive) return;
        Displayable d = current;
        if (d == null) return;
        if (menuOpen) {
            if (type != Emulator.KEY_RELEASED) handleMenuKey(code);
            return;
        }
        if (Keys.isSoftKey(code)) {
            computeSoftKeys(d);
            Command c = code == Keys.SOFT_LEFT ? softLeft : softRight;
            if (c != null) {
                if (type == Emulator.KEY_PRESSED) {
                    if (c == MENU) openMenu(softMenu);
                    else invokeCommand(d, c);
                }
                return;
            }
        }
        d.keyEventInternal(type, code);
    }

    void pointerEvent(int type, int x, int y) {
        if (!alive) return;
        Displayable d = current;
        if (d == null) return;
        if (menuOpen) {
            if (type != Emulator.POINTER_PRESSED) return;
            if (x >= menuX && x < menuX + menuW && y >= menuY + 2 && y < menuY + 2 + menuRows * menuRowH) {
                menuSel = menuTop + (y - menuY - 2) / menuRowH;
                handleMenuKey(Keys.FIRE);
            } else if (y >= height - softBarHeight()) {
                handleMenuKey(x < width / 2 ? Keys.SOFT_LEFT : Keys.SOFT_RIGHT);
            } else {
                closeMenu();
            }
            return;
        }
        if (d.hasSoftBar() && y >= height - softBarHeight()) {
            if (type == Emulator.POINTER_DRAGGED) return;
            int code = x < width / 2 ? Keys.SOFT_LEFT : Keys.SOFT_RIGHT;
            keyEvent(type == Emulator.POINTER_PRESSED ? Emulator.KEY_PRESSED : Emulator.KEY_RELEASED, code);
            return;
        }
        int top = contentTop(d);
        d.pointerEventInternal(type, x, y - top);
    }
}

package jemu.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.prefs.Preferences;

import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.TransferHandler;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;

import jemu.core.Emulator;
import jemu.core.Keys;
import jemu.core.MidletSuite;

/** Ventana principal del emulador para PC. */
final class EmulatorWindow {
    static final int[][] RESOLUTIONS = {
            {128, 128}, {128, 160}, {176, 208}, {176, 220}, {208, 208}, {240, 320}, {320, 240}, {352, 416}, {360, 640}
    };

    private final Preferences prefs = Preferences.userNodeForPackage(EmulatorWindow.class);
    private final JFrame frame = new JFrame("JEmu — emulador J2ME");
    private final ScreenPanel panel = new ScreenPanel();
    private final JLabel status = new JLabel(" ");
    private final Object imageLock = new Object();
    private final Set<Integer> pressed = new HashSet<>();

    private int screenW, screenH, scale;
    private boolean antialias = true;
    private volatile boolean sound = true;
    private BufferedImage image;
    private volatile Emulator emu;
    private MidletSuite suite;
    private MidletSuite.Entry entry;
    private String exitMessage;

    EmulatorWindow(int w, int h, int scale) {
        this.screenW = w;
        this.screenH = h;
        this.scale = scale;
        image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        buildUi();
    }

    JFrame frame() {
        return frame;
    }

    boolean isSoundEnabled() {
        return sound;
    }

    void setAntialias(boolean aa) {
        antialias = aa;
    }

    void setSound(boolean on) {
        sound = on;
    }

    // ------------------------------------------------------------ interfaz

    private void buildUi() {
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                stopEmulator();
                System.exit(0);
            }
        });
        status.setBorder(new EmptyBorder(2, 6, 2, 6));
        status.setFont(status.getFont().deriveFont(11f));
        frame.getContentPane().setLayout(new BorderLayout());
        frame.getContentPane().add(panel, BorderLayout.CENTER);
        frame.getContentPane().add(status, BorderLayout.SOUTH);
        frame.setJMenuBar(buildMenu());
        panel.updateSize();
        frame.pack();
        frame.setLocationByPlatform(true);
        new Timer(1000, e -> updateStatus()).start();
    }

    private JMenuBar buildMenu() {
        JMenuBar bar = new JMenuBar();
        int ctrl = java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();

        JMenu file = new JMenu("Archivo");
        file.add(item("Abrir .jar / .jad…", KeyStroke.getKeyStroke(KeyEvent.VK_O, ctrl), this::chooseFile));
        file.add(item("Reiniciar juego", KeyStroke.getKeyStroke(KeyEvent.VK_R, ctrl), this::restart));
        file.add(item("Detener juego", null, () -> {
            stopEmulator();
            exitMessage = "Juego detenido";
            panel.repaint();
        }));
        file.addSeparator();
        file.add(item("Guardar captura…", KeyStroke.getKeyStroke(KeyEvent.VK_S, ctrl), this::chooseScreenshot));
        file.add(item("Abrir carpeta de partidas guardadas", null, () -> {
            try {
                java.awt.Desktop.getDesktop().open(new File(System.getProperty("user.home"), ".jemu"));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, "Las partidas se guardan en ~/.jemu/rms");
            }
        }));
        file.addSeparator();
        file.add(item("Salir", KeyStroke.getKeyStroke(KeyEvent.VK_Q, ctrl), frame::dispose));
        bar.add(file);

        JMenu view = new JMenu("Ver");
        ButtonGroup sg = new ButtonGroup();
        for (int s = 1; s <= 4; s++) {
            final int sc = s;
            JRadioButtonMenuItem mi = new JRadioButtonMenuItem("Escala " + s + "x", s == scale);
            mi.addActionListener(e -> {
                scale = sc;
                panel.updateSize();
                frame.pack();
            });
            sg.add(mi);
            view.add(mi);
        }
        view.addSeparator();
        JMenu res = new JMenu("Resolución de pantalla");
        ButtonGroup rg = new ButtonGroup();
        for (int[] r : RESOLUTIONS) {
            JRadioButtonMenuItem mi = new JRadioButtonMenuItem(r[0] + " × " + r[1], r[0] == screenW && r[1] == screenH);
            mi.addActionListener(e -> setResolution(r[0], r[1]));
            rg.add(mi);
            res.add(mi);
        }
        view.add(res);
        JCheckBoxMenuItem aa = new JCheckBoxMenuItem("Suavizar texto", antialias);
        aa.addActionListener(e -> {
            antialias = aa.isSelected();
            if (emu != null) restart();
        });
        view.add(aa);
        JCheckBoxMenuItem snd = new JCheckBoxMenuItem("Sonido", sound);
        snd.addActionListener(e -> {
            sound = snd.isSelected();
            if (emu != null) restart();
        });
        view.add(snd);
        bar.add(view);

        JMenu help = new JMenu("Ayuda");
        help.add(item("Controles", KeyStroke.getKeyStroke(KeyEvent.VK_F12, 0), this::showControls));
        help.add(item("Acerca de", null, () -> JOptionPane.showMessageDialog(frame,
                "JEmu 0.1 — emulador de juegos J2ME (MIDP 2.0 / CLDC 1.1)\n"
                        + "Implementación propia de las APIs javax.microedition.*\n"
                        + "más extensiones Nokia (FullCanvas, DirectGraphics, Sound).",
                "Acerca de JEmu", JOptionPane.INFORMATION_MESSAGE)));
        bar.add(help);
        return bar;
    }

    private static JMenuItem item(String text, KeyStroke ks, Runnable action) {
        JMenuItem mi = new JMenuItem(new AbstractAction(text) {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
        if (ks != null) mi.setAccelerator(ks);
        return mi;
    }

    private void showControls() {
        JOptionPane.showMessageDialog(frame,
                "Flechas ............ cruceta (arriba/abajo/izquierda/derecha)\n"
                        + "Enter / Espacio .... OK / disparo (tecla central)\n"
                        + "F1 / Q ............. tecla de función izquierda\n"
                        + "F2 / E / Esc ....... tecla de función derecha\n"
                        + "0-9 (y teclado num.) teclas numéricas\n"
                        + "* / Z .............. asterisco     # / X ...... almohadilla\n"
                        + "Retroceso .......... borrar (C)\n"
                        + "Ratón .............. pantalla táctil; clic en la barra inferior = teclas de función\n\n"
                        + "Arrastra un .jar o .jad a la ventana para abrirlo.",
                "Controles", JOptionPane.INFORMATION_MESSAGE);
    }

    void show() {
        frame.setVisible(true);
        panel.requestFocusInWindow();
    }

    // ------------------------------------------------------------ juegos

    private void chooseFile() {
        JFileChooser fc = new JFileChooser(prefs.get("lastDir", System.getProperty("user.home")));
        fc.setFileFilter(new FileNameExtensionFilter("Juegos J2ME (*.jar, *.jad)", "jar", "jad"));
        if (fc.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            prefs.put("lastDir", fc.getSelectedFile().getParent());
            open(fc.getSelectedFile());
        }
    }

    void open(File f) {
        try {
            MidletSuite s = MidletSuite.load(f);
            List<MidletSuite.Entry> list = s.getMidlets();
            MidletSuite.Entry chosen = list.get(0);
            if (list.size() > 1) {
                chosen = (MidletSuite.Entry) JOptionPane.showInputDialog(frame, "Este paquete contiene varios MIDlets:",
                        "Elegir MIDlet", JOptionPane.QUESTION_MESSAGE, null, list.toArray(), list.get(0));
                if (chosen == null) return;
            }
            suite = s;
            entry = chosen;
            startEmulator();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(frame, ex.getMessage(), "No se pudo abrir el archivo", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void restart() {
        if (suite != null) startEmulator();
    }

    private void setResolution(int w, int h) {
        screenW = w;
        screenH = h;
        synchronized (imageLock) {
            image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        }
        panel.updateSize();
        frame.pack();
        restart();
    }

    private void startEmulator() {
        stopEmulator();
        exitMessage = null;
        synchronized (imageLock) {
            image = new BufferedImage(screenW, screenH, BufferedImage.TYPE_INT_RGB);
        }
        Emulator e = new Emulator(new DesktopPlatform(this, screenW, antialias), screenW, screenH);
        emu = e;
        try {
            e.start(suite, entry);
        } catch (IOException ex) {
            emu = null;
            JOptionPane.showMessageDialog(frame, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        frame.setTitle("JEmu — " + entry.name);
        panel.requestFocusInWindow();
        panel.repaint();
    }

    private void stopEmulator() {
        Emulator e = emu;
        emu = null;
        pressed.clear();
        if (e != null) e.stop();
    }

    void onMidletExited(Throwable error) {
        SwingUtilities.invokeLater(() -> {
            emu = null;
            if (error != null) {
                exitMessage = "El juego falló al iniciar";
                String msg = error.toString();
                if (error instanceof NoClassDefFoundError || error instanceof ClassNotFoundException) {
                    msg += "\n\nEl juego usa una API que este emulador todavía no implementa.";
                }
                JOptionPane.showMessageDialog(frame, msg, "Error del MIDlet", JOptionPane.ERROR_MESSAGE);
            } else {
                exitMessage = "El juego terminó";
            }
            panel.repaint();
        });
    }

    private void updateStatus() {
        Emulator e = emu;
        if (e == null) {
            status.setText(suite == null ? "Sin juego cargado" : "Detenido — Ctrl+R para reiniciar");
        } else {
            status.setText(entry.name + "  •  " + screenW + "×" + screenH + "  •  F12: controles");
        }
    }

    // ------------------------------------------------------------ pantalla

    void present(int[] pixels, int w, int h) {
        synchronized (imageLock) {
            if (image.getWidth() != w || image.getHeight() != h) return;
            int[] dst = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            System.arraycopy(pixels, 0, dst, 0, Math.min(dst.length, pixels.length));
        }
        panel.repaint();
    }

    void shake(int ms) {
        SwingUtilities.invokeLater(() -> {
            Point p = frame.getLocation();
            Timer t = new Timer(30, null);
            long end = System.currentTimeMillis() + Math.min(ms, 600);
            t.addActionListener(ev -> {
                if (System.currentTimeMillis() > end) {
                    frame.setLocation(p);
                    t.stop();
                } else {
                    frame.setLocation(p.x + (int) (Math.random() * 6 - 3), p.y + (int) (Math.random() * 6 - 3));
                }
            });
            t.start();
        });
    }

    void saveScreenshot(File f) throws IOException {
        BufferedImage copy;
        synchronized (imageLock) {
            copy = new BufferedImage(image.getWidth() * scale, image.getHeight() * scale, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = copy.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(image, 0, 0, copy.getWidth(), copy.getHeight(), null);
            g.dispose();
        }
        ImageIO.write(copy, "png", f);
    }

    private void chooseScreenshot() {
        JFileChooser fc = new JFileChooser(prefs.get("lastDir", System.getProperty("user.home")));
        fc.setSelectedFile(new File("captura.png"));
        if (fc.showSaveDialog(frame) == JFileChooser.APPROVE_OPTION) {
            try {
                saveScreenshot(fc.getSelectedFile());
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(frame, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    // ------------------------------------------------------------ teclado

    /** Traduce una tecla del PC a un código de tecla J2ME (0 = sin asignar). */
    static int mapKey(KeyEvent e) {
        switch (e.getKeyCode()) {
            case KeyEvent.VK_UP: case KeyEvent.VK_KP_UP: return Keys.UP;
            case KeyEvent.VK_DOWN: case KeyEvent.VK_KP_DOWN: return Keys.DOWN;
            case KeyEvent.VK_LEFT: case KeyEvent.VK_KP_LEFT: return Keys.LEFT;
            case KeyEvent.VK_RIGHT: case KeyEvent.VK_KP_RIGHT: return Keys.RIGHT;
            case KeyEvent.VK_ENTER: case KeyEvent.VK_SPACE: return Keys.FIRE;
            case KeyEvent.VK_F1: case KeyEvent.VK_Q: return Keys.SOFT_LEFT;
            case KeyEvent.VK_F2: case KeyEvent.VK_E: case KeyEvent.VK_ESCAPE: return Keys.SOFT_RIGHT;
            case KeyEvent.VK_BACK_SPACE: case KeyEvent.VK_DELETE: return Keys.CLEAR;
            case KeyEvent.VK_MULTIPLY: case KeyEvent.VK_Z: case KeyEvent.VK_ASTERISK: return Keys.STAR;
            case KeyEvent.VK_X: case KeyEvent.VK_NUMBER_SIGN: case KeyEvent.VK_DIVIDE: return Keys.POUND;
            default:
                break;
        }
        int k = e.getKeyCode();
        if (k >= KeyEvent.VK_0 && k <= KeyEvent.VK_9) {
            if ((e.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0 && k == KeyEvent.VK_3) return Keys.POUND;
            if ((e.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0 && k == KeyEvent.VK_8) return Keys.STAR;
            return Keys.NUM0 + (k - KeyEvent.VK_0);
        }
        if (k >= KeyEvent.VK_NUMPAD0 && k <= KeyEvent.VK_NUMPAD9) return Keys.NUM0 + (k - KeyEvent.VK_NUMPAD0);
        return 0;
    }

    void releaseAllKeys() {
        Emulator e = emu;
        synchronized (pressed) {
            if (e != null) for (int code : pressed) e.keyEvent(Emulator.KEY_RELEASED, code);
            pressed.clear();
        }
    }

    /** Pulsación programada (opción --keys de la línea de comandos). */
    void tapKey(int code) {
        Emulator e = emu;
        if (e == null) return;
        e.keyEvent(Emulator.KEY_PRESSED, code);
        e.keyEvent(Emulator.KEY_RELEASED, code);
    }

    // ------------------------------------------------------------ panel

    private final class ScreenPanel extends JPanel {
        private int offX, offY;

        ScreenPanel() {
            setBackground(new Color(0x202124));
            setFocusable(true);
            setFocusTraversalKeysEnabled(false);
            addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent ev) {
                    if (ev.isControlDown() || ev.isMetaDown()) return; // atajos del menú
                    int code = mapKey(ev);
                    Emulator e = emu;
                    if (code == 0 || e == null) return;
                    boolean repeat;
                    synchronized (pressed) {
                        repeat = !pressed.add(code);
                    }
                    e.keyEvent(repeat ? Emulator.KEY_REPEATED : Emulator.KEY_PRESSED, code);
                    ev.consume();
                }

                @Override
                public void keyReleased(KeyEvent ev) {
                    int code = mapKey(ev);
                    Emulator e = emu;
                    if (code == 0 || e == null) return;
                    synchronized (pressed) {
                        pressed.remove(code);
                    }
                    e.keyEvent(Emulator.KEY_RELEASED, code);
                    ev.consume();
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusLost(FocusEvent e) {
                    releaseAllKeys();
                }
            });
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent ev) {
                    requestFocusInWindow();
                    pointer(Emulator.POINTER_PRESSED, ev);
                }

                @Override
                public void mouseReleased(MouseEvent ev) {
                    pointer(Emulator.POINTER_RELEASED, ev);
                }

                @Override
                public void mouseDragged(MouseEvent ev) {
                    pointer(Emulator.POINTER_DRAGGED, ev);
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
            setTransferHandler(new TransferHandler() {
                @Override
                public boolean canImport(TransferSupport s) {
                    return s.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
                }

                @Override
                @SuppressWarnings("unchecked")
                public boolean importData(TransferSupport s) {
                    try {
                        List<File> files = (List<File>) s.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                        if (!files.isEmpty()) {
                            SwingUtilities.invokeLater(() -> open(files.get(0)));
                            return true;
                        }
                    } catch (Exception ignored) {
                    }
                    return false;
                }
            });
        }

        void updateSize() {
            setPreferredSize(new Dimension(screenW * scale, screenH * scale));
            revalidate();
        }

        private void pointer(int type, MouseEvent ev) {
            Emulator e = emu;
            if (e == null) return;
            int x = (ev.getX() - offX) / scale, y = (ev.getY() - offY) / scale;
            if (type != Emulator.POINTER_DRAGGED && (x < 0 || y < 0 || x >= screenW || y >= screenH)) return;
            e.pointerEvent(type, Math.max(0, Math.min(screenW - 1, x)), Math.max(0, Math.min(screenH - 1, y)));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            int w = screenW * scale, h = screenH * scale;
            offX = Math.max(0, (getWidth() - w) / 2);
            offY = Math.max(0, (getHeight() - h) / 2);
            if (emu == null && exitMessage == null) {
                drawWelcome(g, w, h);
                return;
            }
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            synchronized (imageLock) {
                g.drawImage(image, offX, offY, w, h, null);
            }
            if (emu == null && exitMessage != null) {
                g.setColor(new Color(0, 0, 0, 170));
                g.fillRect(offX, offY, w, h);
                centered(g, exitMessage, offY + h / 2 - 8, 14f, Color.WHITE);
                centered(g, "Ctrl+R: reiniciar   •   Ctrl+O: abrir otro", offY + h / 2 + 14, 11f, new Color(0xBBBBBB));
            }
        }

        private void drawWelcome(Graphics2D g, int w, int h) {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(new Color(0x2B5797));
            g.fillRect(offX, offY, w, h);
            int cy = offY + h / 2;
            centered(g, "JEmu", cy - 30, 26f, Color.WHITE);
            centered(g, "Emulador de juegos J2ME", cy, 12f, new Color(0xDDE6F5));
            centered(g, "Archivo → Abrir  (Ctrl+O)", cy + 26, 12f, Color.WHITE);
            centered(g, "o arrastra aquí un .jar / .jad", cy + 44, 12f, new Color(0xDDE6F5));
        }

        private void centered(Graphics2D g, String s, int y, float size, Color c) {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(getFont().deriveFont(Font.BOLD, size));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(c);
            g.drawString(s, (getWidth() - fm.stringWidth(s)) / 2, y);
        }
    }

    JComponent screenComponent() {
        return panel;
    }
}

package jemu.desktop;

import java.io.File;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

import jemu.core.Keys;

/**
 * Uso: jemu [juego.jar|juego.jad] [--size 240x320] [--scale 2] [--no-aa] [--mute]
 *           [--keys 1500:FIRE,300:DOWN] [--screenshot salida.png --delay 3000]
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        int w = 240, h = 320, scale = 2;
        boolean aa = true, mute = false;
        String file = null, keys = null, shot = null;
        int delay = 3000;
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            switch (a) {
                case "--size": {
                    String[] p = args[++i].toLowerCase().split("x");
                    w = Integer.parseInt(p[0]);
                    h = Integer.parseInt(p[1]);
                    break;
                }
                case "--scale": scale = Math.max(1, Math.min(6, Integer.parseInt(args[++i]))); break;
                case "--no-aa": aa = false; break;
                case "--mute": mute = true; break;
                case "--keys": keys = args[++i]; break;
                case "--screenshot": shot = args[++i]; break;
                case "--delay": delay = Integer.parseInt(args[++i]); break;
                case "-h": case "--help":
                    System.out.println("Uso: jemu [juego.jar|juego.jad] [--size 240x320] [--scale 2] [--no-aa] [--mute]\n"
                            + "          [--keys 1500:FIRE,300:DOWN] [--screenshot salida.png --delay 3000]");
                    return;
                default:
                    if (a.startsWith("--")) {
                        System.err.println("Opción desconocida: " + a);
                        System.exit(2);
                    }
                    file = a;
            }
        }
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        final int fw = w, fh = h, fs = scale, fdelay = delay;
        final boolean faa = aa, fmute = mute;
        final String ffile = file, fkeys = keys, fshot = shot;
        SwingUtilities.invokeLater(() -> {
            EmulatorWindow win = new EmulatorWindow(fw, fh, fs);
            win.setAntialias(faa);
            win.setSound(!fmute);
            win.show();
            if (ffile != null) win.open(new File(ffile));
            if (fkeys != null) scheduleKeys(win, fkeys.split(","), 0);
            if (fshot != null) {
                Timer t = new Timer(fdelay, e -> {
                    try {
                        win.saveScreenshot(new File(fshot));
                        System.out.println("Captura guardada en " + fshot);
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                    System.exit(0);
                });
                t.setRepeats(false);
                t.start();
            }
        });
    }

    /** Secuencia "espera_ms:TECLA" separada por comas; TECLA = UP, DOWN, LEFT, RIGHT, FIRE, SOFT1, SOFT2, 0-9, STAR, POUND. */
    private static void scheduleKeys(EmulatorWindow win, String[] steps, int index) {
        if (index >= steps.length) return;
        String[] p = steps[index].trim().split(":");
        Timer t = new Timer(Integer.parseInt(p[0]), e -> {
            win.tapKey(keyCode(p[1]));
            scheduleKeys(win, steps, index + 1);
        });
        t.setRepeats(false);
        t.start();
    }

    private static int keyCode(String name) {
        switch (name.toUpperCase()) {
            case "UP": return Keys.UP;
            case "DOWN": return Keys.DOWN;
            case "LEFT": return Keys.LEFT;
            case "RIGHT": return Keys.RIGHT;
            case "FIRE": return Keys.FIRE;
            case "SOFT1": return Keys.SOFT_LEFT;
            case "SOFT2": return Keys.SOFT_RIGHT;
            case "STAR": return Keys.STAR;
            case "POUND": return Keys.POUND;
            default:
                if (name.length() == 1 && Character.isDigit(name.charAt(0))) return name.charAt(0);
                throw new IllegalArgumentException("Tecla desconocida: " + name);
        }
    }
}

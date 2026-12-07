package jemu.core;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.LcduiAccess;
import javax.microedition.midlet.MIDlet;
import javax.microedition.midlet.MidletAccess;

/**
 * Punto de entrada del núcleo: carga un MIDlet desde un .jar y lo ejecuta
 * sobre la implementación propia de MIDP 2.0 / CLDC 1.1.
 *
 * Solo hay un emulador activo a la vez (las APIs MIDP son estáticas).
 */
public final class Emulator {

    private static volatile Emulator current;

    public final Platform platform;
    public final int screenWidth;
    public final int screenHeight;

    private MidletSuite suite;
    private URLClassLoader loader;
    private EventQueue events;
    private Display display;
    private MIDlet midlet;
    private volatile boolean running;
    private ThreadGroup group;

    public Emulator(Platform platform, int screenWidth, int screenHeight) {
        if (screenWidth < 64 || screenHeight < 64) throw new IllegalArgumentException("Pantalla demasiado pequeña");
        this.platform = platform;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
    }

    /** El emulador en ejecución. Lo usan las clases javax.microedition.*. */
    public static Emulator get() {
        Emulator e = current;
        if (e == null) throw new IllegalStateException("No hay ningún MIDlet en ejecución");
        return e;
    }

    public static Emulator getOrNull() {
        return current;
    }

    /** Arranca el MIDlet indicado. Si había otro emulador en marcha, lo detiene. */
    public void start(MidletSuite suite, MidletSuite.Entry entry) throws IOException {
        Emulator prev = current;
        if (prev != null) prev.stop();
        current = this;
        this.suite = suite;
        this.loader = new URLClassLoader(new URL[]{suite.jarFile.toURI().toURL()}, Emulator.class.getClassLoader());
        this.events = new EventQueue();
        this.display = LcduiAccess.createDisplay(this);
        this.running = true;

        group = new ThreadGroup("midlet") {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                if (!running) return;
                System.err.println("[jemu] Excepción no capturada en el hilo '" + t.getName() + "':");
                e.printStackTrace();
            }
        };
        Thread eventThread = new Thread(group, events::loop, "J2ME-Event");
        eventThread.setDaemon(true);
        eventThread.start();

        final String className = entry.className;
        events.post(() -> {
            try {
                Class<?> cls = Class.forName(className, true, loader);
                java.lang.reflect.Constructor<?> c = cls.getDeclaredConstructor();
                c.setAccessible(true);
                midlet = (MIDlet) c.newInstance();
                MidletAccess.startApp(midlet);
            } catch (Throwable t) {
                Throwable cause = t instanceof java.lang.reflect.InvocationTargetException ? t.getCause() : t;
                System.err.println("[jemu] No se pudo iniciar el MIDlet " + className);
                cause.printStackTrace();
                running = false;
                platform.midletExited(cause);
            }
        });
    }

    /** Detiene el MIDlet: destroyApp(true), corta el hilo de eventos e interrumpe sus hilos. */
    public void stop() {
        if (!running && events == null) return;
        final MIDlet m = midlet;
        if (running && m != null && events != null && events.isRunning()) {
            final CountDownLatch done = new CountDownLatch(1);
            events.post(() -> {
                try {
                    MidletAccess.destroyApp(m, true);
                } catch (Throwable ignored) {
                } finally {
                    done.countDown();
                }
            });
            try {
                done.await(1, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
            }
        }
        running = false;
        if (display != null) LcduiAccess.shutdown(display);
        if (events != null) events.stop();
        if (group != null) group.interrupt();
        if (current == this) current = null;
        // No cerramos el ClassLoader: puede haber hilos del juego que aún terminan.
    }

    /** Llamado por MIDlet.notifyDestroyed(). */
    public void onMidletDestroyed() {
        if (!running) return;
        running = false;
        if (display != null) LcduiAccess.shutdown(display);
        if (events != null) events.stop();
        if (group != null) group.interrupt();
        platform.midletExited(null);
    }

    public boolean isRunning() {
        return running;
    }

    public MidletSuite getSuite() {
        return suite;
    }

    public ClassLoader getClassLoader() {
        return loader;
    }

    public EventQueue getEvents() {
        return events;
    }

    public Display getDisplay() {
        return display;
    }

    public MIDlet getMidlet() {
        return midlet;
    }

    public String getAppProperty(String key) {
        return suite == null ? null : suite.getProperty(key);
    }

    /** Recurso dentro del .jar del juego. Los nombres MIDP son absolutos ("/img/a.png"). */
    public InputStream getResourceAsStream(String name) {
        if (name == null || loader == null) return null;
        while (name.startsWith("/")) name = name.substring(1);
        return loader.getResourceAsStream(name);
    }

    public File getStorageDir() {
        File dir = new File(new File(platform.getStorageDir(), "rms"), suite.getStorageId());
        if (!dir.isDirectory() && !dir.mkdirs()) {
            System.err.println("[jemu] No se pudo crear " + dir);
        }
        return dir;
    }

    // ---- Entrada (se puede llamar desde cualquier hilo) ----

    public static final int KEY_PRESSED = 0, KEY_RELEASED = 1, KEY_REPEATED = 2;
    public static final int POINTER_PRESSED = 0, POINTER_RELEASED = 1, POINTER_DRAGGED = 2;

    public void keyEvent(final int type, final int keyCode) {
        if (!running) return;
        events.post(() -> LcduiAccess.keyEvent(display, type, keyCode));
    }

    /** Coordenadas en píxeles de la pantalla emulada. */
    public void pointerEvent(final int type, final int x, final int y) {
        if (!running) return;
        events.post(() -> LcduiAccess.pointerEvent(display, type, x, y));
    }

    /** Fuerza un repintado completo (p. ej. tras mostrar la ventana). */
    public void refresh() {
        if (!running) return;
        events.post(() -> LcduiAccess.repaintAll(display));
    }
}

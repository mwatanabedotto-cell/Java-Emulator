package jemu.core;

import java.util.ArrayDeque;

/**
 * Hilo de eventos único, como en un teléfono MIDP: teclas, comandos, paint()
 * y callSerially() se ejecutan aquí, nunca en paralelo entre sí.
 */
public final class EventQueue {
    private final Object lock = new Object();
    private final ArrayDeque<Runnable> queue = new ArrayDeque<>();
    private boolean repaintPending;
    private boolean painting;
    private Runnable repaintHandler;
    private volatile boolean running = true;
    private volatile Thread thread;

    public void setRepaintHandler(Runnable handler) {
        this.repaintHandler = handler;
    }

    public void post(Runnable r) {
        synchronized (lock) {
            if (!running) return;
            queue.addLast(r);
            lock.notifyAll();
        }
    }

    public void requestRepaint() {
        synchronized (lock) {
            if (!running) return;
            repaintPending = true;
            lock.notifyAll();
        }
    }

    public boolean isEventThread() {
        return Thread.currentThread() == thread;
    }

    /** Bloquea hasta que se hayan pintado las peticiones de repaint pendientes. */
    public void serviceRepaints() {
        if (isEventThread()) {
            boolean doPaint;
            synchronized (lock) {
                doPaint = repaintPending;
                repaintPending = false;
            }
            if (doPaint) paint();
            return;
        }
        long deadline = System.currentTimeMillis() + 500;
        synchronized (lock) {
            while (running && (repaintPending || painting)) {
                long left = deadline - System.currentTimeMillis();
                if (left <= 0) break; // evita bloqueos mutuos con el hilo de eventos
                try {
                    lock.wait(left);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private void paint() {
        Runnable h = repaintHandler;
        if (h == null) return;
        try {
            h.run();
        } catch (Throwable t) {
            System.err.println("[jemu] Excepción en paint():");
            t.printStackTrace();
        }
    }

    /** Bucle principal; se ejecuta en el hilo de eventos. */
    public void loop() {
        thread = Thread.currentThread();
        while (true) {
            Runnable task = null;
            boolean doPaint = false;
            synchronized (lock) {
                while (running && queue.isEmpty() && !repaintPending) {
                    try {
                        lock.wait();
                    } catch (InterruptedException e) {
                        // el MIDlet puede interrumpir hilos de su grupo; seguimos si aún estamos activos
                    }
                }
                if (!running) return;
                // Los repintados van primero: así los bucles basados en callSerially() pintan cada frame.
                if (repaintPending) {
                    repaintPending = false;
                    painting = true;
                    doPaint = true;
                } else {
                    task = queue.pollFirst();
                }
            }
            if (doPaint) {
                paint();
                synchronized (lock) {
                    painting = false;
                    lock.notifyAll();
                }
            } else if (task != null) {
                try {
                    task.run();
                } catch (Throwable t) {
                    System.err.println("[jemu] Excepción no capturada en el hilo de eventos:");
                    t.printStackTrace();
                }
            }
        }
    }

    public void stop() {
        synchronized (lock) {
            running = false;
            queue.clear();
            lock.notifyAll();
        }
    }

    public boolean isRunning() {
        return running;
    }
}

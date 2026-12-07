package javax.microedition.midlet;

/** Uso interno del emulador: invoca los métodos protegidos del ciclo de vida. */
public final class MidletAccess {
    private MidletAccess() {
    }

    public static void startApp(MIDlet m) throws MIDletStateChangeException {
        m.startApp();
    }

    public static void pauseApp(MIDlet m) {
        m.pauseApp();
    }

    public static void destroyApp(MIDlet m, boolean unconditional) throws MIDletStateChangeException {
        m.destroyApp(unconditional);
    }
}

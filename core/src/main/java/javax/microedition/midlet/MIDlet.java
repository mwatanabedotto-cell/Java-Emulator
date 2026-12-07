package javax.microedition.midlet;

import javax.microedition.io.ConnectionNotFoundException;

import jemu.core.Emulator;

public abstract class MIDlet {

    protected MIDlet() {
    }

    protected abstract void startApp() throws MIDletStateChangeException;

    protected abstract void pauseApp();

    protected abstract void destroyApp(boolean unconditional) throws MIDletStateChangeException;

    public final void notifyDestroyed() {
        Emulator e = Emulator.getOrNull();
        if (e != null) e.onMidletDestroyed();
    }

    public final void notifyPaused() {
    }

    public final void resumeRequest() {
    }

    public final String getAppProperty(String key) {
        Emulator e = Emulator.getOrNull();
        return e == null ? null : e.getAppProperty(key);
    }

    public final boolean platformRequest(String url) throws ConnectionNotFoundException {
        Emulator e = Emulator.getOrNull();
        if (e == null || url == null || url.length() == 0) return false;
        if (!e.platform.platformRequest(url)) throw new ConnectionNotFoundException(url);
        return false;
    }

    /** 1 = permitido. El emulador concede todos los permisos. */
    public final int checkPermission(String permission) {
        return 1;
    }
}

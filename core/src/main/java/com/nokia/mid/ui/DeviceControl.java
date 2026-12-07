package com.nokia.mid.ui;

import jemu.core.Emulator;

public class DeviceControl {
    private DeviceControl() {
    }

    public static void setLights(int num, int level) {
    }

    public static void flashLights(long duration) {
    }

    public static void startVibra(int freq, long duration) {
        Emulator e = Emulator.getOrNull();
        if (e != null) e.platform.vibrate((int) duration);
    }

    public static void stopVibra() {
    }
}

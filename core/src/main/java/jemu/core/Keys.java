package jemu.core;

/** Códigos de tecla estilo Nokia/Sony Ericsson, los más usados por los juegos J2ME. */
public final class Keys {
    private Keys() {}

    public static final int NUM0 = 48, NUM1 = 49, NUM2 = 50, NUM3 = 51, NUM4 = 52,
            NUM5 = 53, NUM6 = 54, NUM7 = 55, NUM8 = 56, NUM9 = 57;
    public static final int STAR = 42, POUND = 35;
    public static final int UP = -1, DOWN = -2, LEFT = -3, RIGHT = -4, FIRE = -5;
    public static final int SOFT_LEFT = -6, SOFT_RIGHT = -7, CLEAR = -8;
    public static final int SEND = -10, END = -11;

    public static boolean isSoftKey(int code) {
        return code == SOFT_LEFT || code == SOFT_RIGHT;
    }
}

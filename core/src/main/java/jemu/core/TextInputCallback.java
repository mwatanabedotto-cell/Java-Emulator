package jemu.core;

public interface TextInputCallback {
    /** @param text el texto introducido, o null si el usuario canceló */
    void onTextInput(String text);
}

package javax.microedition.lcdui;

import java.util.Hashtable;
import java.util.LinkedHashMap;
import java.util.Map;

import jemu.core.Emulator;
import jemu.core.FontBackend;
import jemu.core.Platform;

public final class Font {
    public static final int FACE_SYSTEM = 0, FACE_MONOSPACE = 32, FACE_PROPORTIONAL = 64;
    public static final int STYLE_PLAIN = 0, STYLE_BOLD = 1, STYLE_ITALIC = 2, STYLE_UNDERLINED = 4;
    public static final int SIZE_SMALL = 8, SIZE_MEDIUM = 0, SIZE_LARGE = 16;
    public static final int FONT_STATIC_TEXT = 0, FONT_INPUT_TEXT = 1;

    private static final Hashtable<Integer, Font> cache = new Hashtable<>();
    private static Platform cachePlatform;

    private final int face, style, size;
    final FontBackend backend;
    private final Map<String, FontBackend.GlyphRun> runs = new LinkedHashMap<String, FontBackend.GlyphRun>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, FontBackend.GlyphRun> e) {
            return size() > 192;
        }
    };

    private Font(int face, int style, int size, FontBackend backend) {
        this.face = face;
        this.style = style;
        this.size = size;
        this.backend = backend;
    }

    public static Font getDefaultFont() {
        return getFont(FACE_SYSTEM, STYLE_PLAIN, SIZE_MEDIUM);
    }

    public static Font getFont(int fontSpecifier) {
        if (fontSpecifier != FONT_STATIC_TEXT && fontSpecifier != FONT_INPUT_TEXT) {
            throw new IllegalArgumentException();
        }
        return getDefaultFont();
    }

    public static Font getFont(int face, int style, int size) {
        if (face != FACE_SYSTEM && face != FACE_MONOSPACE && face != FACE_PROPORTIONAL) {
            throw new IllegalArgumentException("face");
        }
        if ((style & ~7) != 0) throw new IllegalArgumentException("style");
        if (size != SIZE_SMALL && size != SIZE_MEDIUM && size != SIZE_LARGE) {
            throw new IllegalArgumentException("size");
        }
        Platform p = Emulator.get().platform;
        synchronized (cache) {
            if (cachePlatform != p) {
                cache.clear();
                cachePlatform = p;
            }
            Integer key = face | (style << 8) | (size << 16);
            Font f = cache.get(key);
            if (f == null) {
                f = new Font(face, style, size, p.createFont(face, style, size));
                cache.put(key, f);
            }
            return f;
        }
    }

    public int getStyle() {
        return style;
    }

    public int getSize() {
        return size;
    }

    public int getFace() {
        return face;
    }

    public boolean isPlain() {
        return style == STYLE_PLAIN;
    }

    public boolean isBold() {
        return (style & STYLE_BOLD) != 0;
    }

    public boolean isItalic() {
        return (style & STYLE_ITALIC) != 0;
    }

    public boolean isUnderlined() {
        return (style & STYLE_UNDERLINED) != 0;
    }

    public int getHeight() {
        return backend.getHeight();
    }

    public int getBaselinePosition() {
        return backend.getAscent();
    }

    public int charWidth(char ch) {
        return backend.charsWidth(new char[]{ch}, 0, 1);
    }

    public int charsWidth(char[] ch, int offset, int length) {
        if (offset < 0 || length < 0 || offset + length > ch.length) throw new ArrayIndexOutOfBoundsException();
        return backend.charsWidth(ch, offset, length);
    }

    public int stringWidth(String str) {
        return backend.charsWidth(str.toCharArray(), 0, str.length());
    }

    public int substringWidth(String str, int offset, int len) {
        if (offset < 0 || len < 0 || offset + len > str.length()) throw new StringIndexOutOfBoundsException();
        return backend.charsWidth(str.toCharArray(), offset, len);
    }

    FontBackend.GlyphRun render(String s) {
        synchronized (runs) {
            FontBackend.GlyphRun r = runs.get(s);
            if (r == null) {
                r = backend.render(s);
                runs.put(s, r);
            }
            return r;
        }
    }
}

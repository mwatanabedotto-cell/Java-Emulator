package jemu.core;

/** Métricas y rasterizado de una fuente concreta. */
public interface FontBackend {
    int getHeight();

    /** Distancia desde la parte superior hasta la línea base. */
    int getAscent();

    int charsWidth(char[] chars, int offset, int length);

    /**
     * Rasteriza el texto. El resultado tiene getHeight() de alto y la línea base
     * en getAscent(). alpha[y*width+x] = cobertura 0..255.
     */
    GlyphRun render(String text);

    final class GlyphRun {
        public final int width;
        public final int height;
        public final byte[] alpha;

        public GlyphRun(int width, int height, byte[] alpha) {
            this.width = width;
            this.height = height;
            this.alpha = alpha;
        }
    }
}

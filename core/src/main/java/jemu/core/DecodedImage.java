package jemu.core;

/** Imagen decodificada: píxeles ARGB no premultiplicados. */
public final class DecodedImage {
    public final int width;
    public final int height;
    public final int[] argb;

    public DecodedImage(int width, int height, int[] argb) {
        this.width = width;
        this.height = height;
        this.argb = argb;
    }
}

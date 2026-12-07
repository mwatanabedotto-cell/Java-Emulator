package javax.microedition.lcdui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import jemu.core.DecodedImage;
import jemu.core.Emulator;

public class Image {
    final int[] data;   // ARGB
    final int width;
    final int height;
    final boolean mutable;
    /** Imágenes mutables con transparencia (Nokia DirectUtils.createImage). */
    final boolean alphaTarget;

    Image(int width, int height, int[] data, boolean mutable, boolean alphaTarget) {
        this.width = width;
        this.height = height;
        this.data = data;
        this.mutable = mutable;
        this.alphaTarget = alphaTarget;
    }

    /** Uso interno (APIs de fabricantes). */
    public static Image createMutableARGB(int width, int height, int argb) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException();
        int[] d = new int[width * height];
        java.util.Arrays.fill(d, argb);
        return new Image(width, height, d, true, (argb >>> 24) != 0xFF);
    }

    public static Image createImage(int width, int height) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException();
        int[] d = new int[width * height];
        java.util.Arrays.fill(d, 0xFFFFFFFF);
        return new Image(width, height, d, true, false);
    }

    public static Image createImage(Image source) {
        if (!source.mutable) return source;
        return new Image(source.width, source.height, source.data.clone(), false, false);
    }

    public static Image createImage(String name) throws IOException {
        if (name == null) throw new NullPointerException();
        InputStream in = Emulator.get().getResourceAsStream(name);
        if (in == null) throw new IOException("Recurso no encontrado: " + name);
        try {
            return createImage(in);
        } finally {
            in.close();
        }
    }

    public static Image createImage(byte[] imageData, int imageOffset, int imageLength) {
        if (imageOffset < 0 || imageLength < 0 || imageOffset + imageLength > imageData.length) {
            throw new ArrayIndexOutOfBoundsException();
        }
        try {
            return decode(imageData, imageOffset, imageLength);
        } catch (IOException e) {
            throw new IllegalArgumentException("Datos de imagen no válidos");
        }
    }

    public static Image createImage(Image image, int x, int y, int width, int height, int transform) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException();
        if (x < 0 || y < 0 || x + width > image.width || y + height > image.height) {
            throw new IllegalArgumentException("Región fuera de la imagen");
        }
        if (transform < 0 || transform > 7) throw new IllegalArgumentException("transform");
        if (!image.mutable && x == 0 && y == 0 && width == image.width && height == image.height && transform == 0) {
            return image;
        }
        int[] out = Graphics.transformRegion(image.data, image.width, x, y, width, height, transform);
        boolean swap = Graphics.swapsAxes(transform);
        return new Image(swap ? height : width, swap ? width : height, out, false, false);
    }

    public static Image createImage(InputStream stream) throws IOException {
        if (stream == null) throw new NullPointerException();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = stream.read(buf)) > 0) bos.write(buf, 0, n);
        byte[] bytes = bos.toByteArray();
        return decode(bytes, 0, bytes.length);
    }

    private static Image decode(byte[] d, int off, int len) throws IOException {
        DecodedImage di = Emulator.get().platform.decodeImage(d, off, len);
        if (di == null) throw new IOException("Formato de imagen no soportado");
        return new Image(di.width, di.height, di.argb, false, false);
    }

    public static Image createRGBImage(int[] rgb, int width, int height, boolean processAlpha) {
        if (rgb == null) throw new NullPointerException();
        if (width <= 0 || height <= 0) throw new IllegalArgumentException();
        if (rgb.length < width * height) throw new ArrayIndexOutOfBoundsException();
        int[] d = new int[width * height];
        if (processAlpha) {
            System.arraycopy(rgb, 0, d, 0, d.length);
        } else {
            for (int i = 0; i < d.length; i++) d[i] = rgb[i] | 0xFF000000;
        }
        return new Image(width, height, d, false, false);
    }

    public Graphics getGraphics() {
        if (!mutable) throw new IllegalStateException("La imagen es inmutable");
        return new Graphics(data, width, height, this);
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public boolean isMutable() {
        return mutable;
    }

    public void getRGB(int[] rgbData, int offset, int scanlength, int x, int y, int width, int height) {
        if (x < 0 || y < 0 || x + width > this.width || y + height > this.height) {
            throw new IllegalArgumentException("Región fuera de la imagen");
        }
        if (width <= 0 || height <= 0) return;
        if (Math.abs(scanlength) < width) throw new IllegalArgumentException("scanlength");
        for (int j = 0; j < height; j++) {
            System.arraycopy(data, (y + j) * this.width + x, rgbData, offset + j * scanlength, width);
        }
    }
}

package javax.microedition.lcdui;

import java.util.Arrays;

import jemu.core.FontBackend;

/**
 * Rasterizador por software sobre un búfer ARGB. Es independiente de la
 * plataforma: lo mismo funciona en Swing que en Android.
 */
public class Graphics {
    public static final int HCENTER = 1, VCENTER = 2, LEFT = 4, RIGHT = 8, TOP = 16, BOTTOM = 32, BASELINE = 64;
    public static final int SOLID = 0, DOTTED = 1;

    final int[] buf;
    final int bw, bh;
    final Image image; // null cuando se pinta en la pantalla

    private int tx, ty;
    // Recorte lógico (absoluto, tal como lo fijó el juego) y efectivo (intersección con el búfer).
    private int clipX, clipY, clipW, clipH;
    private int ex1, ey1, ex2, ey2; // exclusivos en x2/y2
    private int color = 0xFF000000; // ARGB; alfa < 255 solo vía Nokia DirectGraphics
    private Font font;
    private int stroke = SOLID;
    private int dotPhase;

    Graphics(int[] buf, int w, int h, Image image) {
        this.buf = buf;
        this.bw = w;
        this.bh = h;
        this.image = image;
        reset();
    }

    final void reset() {
        tx = ty = 0;
        setClipAbs(0, 0, bw, bh);
        color = 0xFF000000;
        font = null;
        stroke = SOLID;
    }

    // ------------------------------------------------------------ estado

    public void translate(int x, int y) {
        tx += x;
        ty += y;
    }

    public int getTranslateX() {
        return tx;
    }

    public int getTranslateY() {
        return ty;
    }

    public int getColor() {
        return color & 0xFFFFFF;
    }

    public int getRedComponent() {
        return (color >> 16) & 0xFF;
    }

    public int getGreenComponent() {
        return (color >> 8) & 0xFF;
    }

    public int getBlueComponent() {
        return color & 0xFF;
    }

    public int getGrayScale() {
        return (getRedComponent() * 76 + getGreenComponent() * 150 + getBlueComponent() * 29) >> 8;
    }

    public void setColor(int red, int green, int blue) {
        if ((red | green | blue) < 0 || red > 255 || green > 255 || blue > 255) {
            throw new IllegalArgumentException();
        }
        color = 0xFF000000 | (red << 16) | (green << 8) | blue;
    }

    public void setColor(int rgb) {
        color = 0xFF000000 | (rgb & 0xFFFFFF);
    }

    /** Para Nokia DirectGraphics.setARGBColor. */
    void setARGBColor(int argb) {
        color = argb;
    }

    int getARGBColor() {
        return color;
    }

    public void setGrayScale(int value) {
        if (value < 0 || value > 255) throw new IllegalArgumentException();
        setColor(value, value, value);
    }

    public Font getFont() {
        if (font == null) font = Font.getDefaultFont();
        return font;
    }

    public void setFont(Font font) {
        this.font = font;
    }

    public void setStrokeStyle(int style) {
        if (style != SOLID && style != DOTTED) throw new IllegalArgumentException();
        stroke = style;
    }

    public int getStrokeStyle() {
        return stroke;
    }

    public int getClipX() {
        return clipX - tx;
    }

    public int getClipY() {
        return clipY - ty;
    }

    public int getClipWidth() {
        return clipW;
    }

    public int getClipHeight() {
        return clipH;
    }

    public void clipRect(int x, int y, int width, int height) {
        int x1 = Math.max(clipX, x + tx);
        int y1 = Math.max(clipY, y + ty);
        int x2 = Math.min(clipX + clipW, x + tx + width);
        int y2 = Math.min(clipY + clipH, y + ty + height);
        setClipAbs(x1, y1, Math.max(0, x2 - x1), Math.max(0, y2 - y1));
    }

    public void setClip(int x, int y, int width, int height) {
        setClipAbs(x + tx, y + ty, Math.max(0, width), Math.max(0, height));
    }

    private void setClipAbs(int x, int y, int w, int h) {
        clipX = x;
        clipY = y;
        clipW = w;
        clipH = h;
        ex1 = Math.max(0, x);
        ey1 = Math.max(0, y);
        ex2 = Math.min(bw, x + w);
        ey2 = Math.min(bh, y + h);
        if (ex2 < ex1) ex2 = ex1;
        if (ey2 < ey1) ey2 = ey1;
    }

    public int getDisplayColor(int color) {
        return color & 0xFFFFFF;
    }

    // ------------------------------------------------------------ primitivas internas

    private boolean opaqueColor() {
        return (color >>> 24) == 0xFF;
    }

    /** Escribe un píxel ARGB en coordenadas absolutas, mezclando según su alfa. */
    final void blend(int idx, int src) {
        int sa = src >>> 24;
        if (sa == 0) return;
        if (sa == 255) {
            buf[idx] = src;
            return;
        }
        int dst = buf[idx];
        int da = dst >>> 24;
        int inv = 255 - sa;
        if (da == 255) {
            int r = (((src >> 16) & 0xFF) * sa + ((dst >> 16) & 0xFF) * inv) / 255;
            int g = (((src >> 8) & 0xFF) * sa + ((dst >> 8) & 0xFF) * inv) / 255;
            int b = ((src & 0xFF) * sa + (dst & 0xFF) * inv) / 255;
            buf[idx] = 0xFF000000 | (r << 16) | (g << 8) | b;
        } else {
            int oa = sa + da * inv / 255;
            if (oa == 0) {
                buf[idx] = 0;
                return;
            }
            int dw = da * inv / 255;
            int r = (((src >> 16) & 0xFF) * sa + ((dst >> 16) & 0xFF) * dw) / oa;
            int g = (((src >> 8) & 0xFF) * sa + ((dst >> 8) & 0xFF) * dw) / oa;
            int b = ((src & 0xFF) * sa + (dst & 0xFF) * dw) / oa;
            buf[idx] = (oa << 24) | (r << 16) | (g << 8) | b;
        }
    }

    /** Píxel con el color actual (coordenadas absolutas), respetando el recorte y el trazo punteado. */
    private void plot(int x, int y) {
        if (stroke == DOTTED && ((dotPhase++ & 1) != 0)) return;
        if (x < ex1 || x >= ex2 || y < ey1 || y >= ey2) return;
        blend(y * bw + x, color);
    }

    /** Tramo horizontal [x1, x2) absoluto con el color actual. */
    private void hspan(int x1, int x2, int y) {
        if (y < ey1 || y >= ey2) return;
        if (x1 < ex1) x1 = ex1;
        if (x2 > ex2) x2 = ex2;
        if (x1 >= x2) return;
        int row = y * bw;
        if (opaqueColor()) {
            Arrays.fill(buf, row + x1, row + x2, color);
        } else {
            for (int x = x1; x < x2; x++) blend(row + x, color);
        }
    }

    // ------------------------------------------------------------ figuras

    public void drawLine(int x1, int y1, int x2, int y2) {
        x1 += tx;
        y1 += ty;
        x2 += tx;
        y2 += ty;
        dotPhase = 0;
        if (y1 == y2 && stroke == SOLID) {
            hspan(Math.min(x1, x2), Math.max(x1, x2) + 1, y1);
            return;
        }
        int dx = Math.abs(x2 - x1), sx = x1 < x2 ? 1 : -1;
        int dy = -Math.abs(y2 - y1), sy = y1 < y2 ? 1 : -1;
        int err = dx + dy;
        // límite de seguridad para líneas absurdamente largas
        int guard = Math.min(dx - dy + 1, 4 * (bw + bh) + 16);
        while (guard-- > 0) {
            plot(x1, y1);
            if (x1 == x2 && y1 == y2) break;
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x1 += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y1 += sy;
            }
        }
    }

    public void fillRect(int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        x += tx;
        y += ty;
        int y2 = Math.min(y + height, ey2);
        for (int j = Math.max(y, ey1); j < y2; j++) hspan(x, x + width, j);
    }

    public void drawRect(int x, int y, int width, int height) {
        if (width < 0 || height < 0) return;
        if (width == 0 || height == 0) {
            drawLine(x, y, x + width, y + height);
            return;
        }
        drawLine(x, y, x + width - 1, y);
        drawLine(x + width, y, x + width, y + height - 1);
        drawLine(x + width, y + height, x + 1, y + height);
        drawLine(x, y + height, x, y + 1);
    }

    public void drawRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {
        if (width < 0 || height < 0) return;
        int aw = Math.min(Math.abs(arcWidth), width);
        int ah = Math.min(Math.abs(arcHeight), height);
        if (aw == 0 || ah == 0) {
            drawRect(x, y, width, height);
            return;
        }
        int hw = aw / 2, hh = ah / 2;
        if (width - aw > 0) {
            drawLine(x + hw, y, x + width - hw, y);
            drawLine(x + hw, y + height, x + width - hw, y + height);
        }
        if (height - ah > 0) {
            drawLine(x, y + hh, x, y + height - hh);
            drawLine(x + width, y + hh, x + width, y + height - hh);
        }
        drawArc(x, y, aw, ah, 90, 90);
        drawArc(x + width - aw, y, aw, ah, 0, 90);
        drawArc(x, y + height - ah, aw, ah, 180, 90);
        drawArc(x + width - aw, y + height - ah, aw, ah, 270, 90);
    }

    public void fillRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {
        if (width <= 0 || height <= 0) return;
        double rx = Math.min(Math.abs(arcWidth), width) / 2.0;
        double ry = Math.min(Math.abs(arcHeight), height) / 2.0;
        x += tx;
        y += ty;
        for (int j = 0; j < height; j++) {
            double yc = j + 0.5;
            double dy = 0;
            if (yc < ry) dy = ry - yc;
            else if (yc > height - ry) dy = yc - (height - ry);
            int inset = 0;
            if (dy > 0 && ry > 0) {
                double t = dy / ry;
                inset = (int) Math.round(rx - rx * Math.sqrt(Math.max(0, 1 - t * t)));
            }
            hspan(x + inset, x + width - inset, y + j);
        }
    }

    public void fillArc(int x, int y, int width, int height, int startAngle, int arcAngle) {
        if (width <= 0 || height <= 0 || arcAngle == 0) return;
        double rx = width / 2.0, ry = height / 2.0;
        double cx = x + tx + rx, cy = y + ty + ry;
        boolean full = Math.abs(arcAngle) >= 360;
        if (arcAngle < 0) {
            startAngle += arcAngle;
            arcAngle = -arcAngle;
        }
        startAngle = ((startAngle % 360) + 360) % 360;
        int top = y + ty, left = x + tx;
        for (int j = 0; j < height; j++) {
            double py = top + j + 0.5;
            double ny = (py - cy) / ry;
            if (ny * ny > 1) continue;
            double half = rx * Math.sqrt(1 - ny * ny);
            int xs = (int) Math.ceil(cx - half - 0.5);
            int xe = (int) Math.floor(cx + half - 0.5);
            if (full) {
                hspan(xs, xe + 1, top + j);
                continue;
            }
            for (int px = Math.max(xs, left); px <= xe; px++) {
                double nx = (px + 0.5 - cx) / rx;
                double ang = Math.toDegrees(Math.atan2(-ny, nx));
                if (ang < 0) ang += 360;
                double rel = ang - startAngle;
                if (rel < 0) rel += 360;
                if (rel <= arcAngle) hspan(px, px + 1, top + j);
            }
        }
    }

    public void drawArc(int x, int y, int width, int height, int startAngle, int arcAngle) {
        if (width < 0 || height < 0 || arcAngle == 0) return;
        if (arcAngle < 0) {
            startAngle += arcAngle;
            arcAngle = -arcAngle;
        }
        if (arcAngle > 360) arcAngle = 360;
        double rx = width / 2.0, ry = height / 2.0;
        double cx = x + tx + rx, cy = y + ty + ry;
        int steps = Math.max(8, (int) (arcAngle / 360.0 * 2 * Math.PI * Math.max(rx, ry) * 2) + 1);
        int lastX = Integer.MIN_VALUE, lastY = Integer.MIN_VALUE;
        dotPhase = 0;
        for (int i = 0; i <= steps; i++) {
            double a = Math.toRadians(startAngle + arcAngle * (double) i / steps);
            int px = (int) Math.round(cx + rx * Math.cos(a));
            int py = (int) Math.round(cy - ry * Math.sin(a));
            if (px == lastX && py == lastY) continue;
            plot(px, py);
            lastX = px;
            lastY = py;
        }
    }

    public void fillTriangle(int x1, int y1, int x2, int y2, int x3, int y3) {
        fillPolygonAbs(new int[]{x1 + tx, x2 + tx, x3 + tx}, new int[]{y1 + ty, y2 + ty, y3 + ty}, 3);
    }

    /** Relleno de polígono (regla par-impar), coordenadas absolutas. */
    void fillPolygonAbs(int[] xs, int[] ys, int n) {
        if (n < 3) return;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            minY = Math.min(minY, ys[i]);
            maxY = Math.max(maxY, ys[i]);
        }
        minY = Math.max(minY, ey1);
        maxY = Math.min(maxY, ey2 - 1);
        double[] hits = new double[n];
        for (int y = minY; y <= maxY; y++) {
            double sy = y + 0.5;
            int count = 0;
            double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
            for (int i = 0, j = n - 1; i < n; j = i++) {
                int ya = ys[i], yb = ys[j];
                // aristas incluidas: así los triángulos "planos" también se dibujan
                if (Math.min(ya, yb) <= y && Math.max(ya, yb) >= y) {
                    double xa, xb;
                    if (ya == yb) {
                        xa = Math.min(xs[i], xs[j]);
                        xb = Math.max(xs[i], xs[j]);
                    } else {
                        xa = xb = xs[i] + (double) (y - ya) * (xs[j] - xs[i]) / (yb - ya);
                    }
                    lo = Math.min(lo, xa);
                    hi = Math.max(hi, xb);
                }
                if ((ya <= sy) != (yb <= sy)) {
                    hits[count++] = xs[i] + (sy - ya) * (xs[j] - xs[i]) / (double) (yb - ya);
                }
            }
            if (n == 3) { // convexo: un solo tramo que incluye las aristas
                if (lo <= hi) hspan((int) Math.round(lo), (int) Math.round(hi) + 1, y);
                continue;
            }
            Arrays.sort(hits, 0, count);
            for (int k = 0; k + 1 < count; k += 2) {
                hspan((int) Math.ceil(hits[k] - 0.5), (int) Math.floor(hits[k + 1] - 0.5) + 1, y);
            }
        }
    }

    // ------------------------------------------------------------ texto

    public void drawString(String str, int x, int y, int anchor) {
        if (str == null) throw new NullPointerException();
        Font f = getFont();
        if (str.length() == 0) return;
        int w = f.stringWidth(str);
        int h = f.getHeight();
        if (anchor == 0) anchor = TOP | LEFT;
        x += tx;
        y += ty;
        if ((anchor & HCENTER) != 0) x -= w / 2;
        else if ((anchor & RIGHT) != 0) x -= w;
        if ((anchor & BOTTOM) != 0) y -= h;
        else if ((anchor & BASELINE) != 0) y -= f.getBaselinePosition();
        else if ((anchor & VCENTER) != 0) y -= h / 2;
        FontBackend.GlyphRun run = f.render(str);
        drawMask(run, x, y);
        if (f.isUnderlined()) {
            int saved = stroke;
            stroke = SOLID;
            hspan(x, x + w, y + f.getBaselinePosition() + 1);
            stroke = saved;
        }
    }

    private void drawMask(FontBackend.GlyphRun run, int x, int y) {
        int rgb = color & 0xFFFFFF;
        int ca = color >>> 24;
        int y1 = Math.max(y, ey1), y2 = Math.min(y + run.height, ey2);
        int x1 = Math.max(x, ex1), x2 = Math.min(x + run.width, ex2);
        for (int py = y1; py < y2; py++) {
            int srcRow = (py - y) * run.width;
            int dstRow = py * bw;
            for (int px = x1; px < x2; px++) {
                int a = run.alpha[srcRow + px - x] & 0xFF;
                if (a == 0) continue;
                if (ca != 255) a = a * ca / 255;
                blend(dstRow + px, (a << 24) | rgb);
            }
        }
    }

    public void drawSubstring(String str, int offset, int len, int x, int y, int anchor) {
        if (offset < 0 || len < 0 || offset + len > str.length()) throw new StringIndexOutOfBoundsException();
        drawString(str.substring(offset, offset + len), x, y, anchor);
    }

    public void drawChar(char character, int x, int y, int anchor) {
        drawString(String.valueOf(character), x, y, anchor);
    }

    public void drawChars(char[] data, int offset, int length, int x, int y, int anchor) {
        if (offset < 0 || length < 0 || offset + length > data.length) throw new ArrayIndexOutOfBoundsException();
        drawString(new String(data, offset, length), x, y, anchor);
    }

    // ------------------------------------------------------------ imágenes

    public void drawImage(Image img, int x, int y, int anchor) {
        if (img == null) throw new NullPointerException();
        drawRegion(img, 0, 0, img.width, img.height, 0, x, y, anchor);
    }

    public void drawRegion(Image src, int xSrc, int ySrc, int width, int height, int transform,
                           int xDest, int yDest, int anchor) {
        if (src == null) throw new NullPointerException();
        if (src == image && image != null) throw new IllegalArgumentException("Origen y destino son la misma imagen");
        if (transform < 0 || transform > 7) throw new IllegalArgumentException("transform");
        if (width <= 0 || height <= 0) return;
        if (xSrc < 0 || ySrc < 0 || xSrc + width > src.width || ySrc + height > src.height) {
            throw new IllegalArgumentException("Región fuera de la imagen");
        }
        boolean swap = swapsAxes(transform);
        int ow = swap ? height : width;
        int oh = swap ? width : height;
        int x = xDest + tx, y = yDest + ty;
        if (anchor == 0) anchor = TOP | LEFT;
        if ((anchor & HCENTER) != 0) x -= ow / 2;
        else if ((anchor & RIGHT) != 0) x -= ow;
        if ((anchor & VCENTER) != 0) y -= oh / 2;
        else if ((anchor & BOTTOM) != 0) y -= oh;

        int x1 = Math.max(x, ex1), x2 = Math.min(x + ow, ex2);
        int y1 = Math.max(y, ey1), y2 = Math.min(y + oh, ey2);
        if (x1 >= x2 || y1 >= y2) return;
        int[] s = src.data;
        int sw = src.width;
        boolean opaqueSrc = src.mutable && !src.alphaTarget;
        if (transform == 0) {
            for (int py = y1; py < y2; py++) {
                int si = (ySrc + py - y) * sw + xSrc + (x1 - x);
                int di = py * bw + x1;
                if (opaqueSrc) {
                    System.arraycopy(s, si, buf, di, x2 - x1);
                } else {
                    for (int px = x1; px < x2; px++) blend(di++, s[si++]);
                }
            }
            return;
        }
        for (int py = y1; py < y2; py++) {
            int oy = py - y;
            int di = py * bw + x1;
            for (int px = x1; px < x2; px++) {
                int ox = px - x;
                int sx, sy;
                switch (transform) {
                    case 2: sx = width - 1 - ox; sy = oy; break;               // MIRROR
                    case 1: sx = ox; sy = height - 1 - oy; break;              // MIRROR_ROT180
                    case 3: sx = width - 1 - ox; sy = height - 1 - oy; break;  // ROT180
                    case 5: sx = oy; sy = height - 1 - ox; break;              // ROT90
                    case 6: sx = width - 1 - oy; sy = ox; break;               // ROT270
                    case 7: sx = width - 1 - oy; sy = height - 1 - ox; break;  // MIRROR_ROT90
                    case 4: sx = oy; sy = ox; break;                           // MIRROR_ROT270
                    default: sx = ox; sy = oy; break;
                }
                int p = s[(ySrc + sy) * sw + xSrc + sx];
                if (opaqueSrc) buf[di] = p;
                else blend(di, p);
                di++;
            }
        }
    }

    static boolean swapsAxes(int transform) {
        return (transform & 4) != 0;
    }

    /** Copia una región aplicando una transformación de Sprite.TRANS_*. */
    static int[] transformRegion(int[] src, int srcW, int x0, int y0, int w, int h, int transform) {
        boolean swap = swapsAxes(transform);
        int ow = swap ? h : w, oh = swap ? w : h;
        int[] out = new int[ow * oh];
        for (int oy = 0; oy < oh; oy++) {
            for (int ox = 0; ox < ow; ox++) {
                int sx, sy;
                switch (transform) {
                    case 2: sx = w - 1 - ox; sy = oy; break;
                    case 1: sx = ox; sy = h - 1 - oy; break;
                    case 3: sx = w - 1 - ox; sy = h - 1 - oy; break;
                    case 5: sx = oy; sy = h - 1 - ox; break;
                    case 6: sx = w - 1 - oy; sy = ox; break;
                    case 7: sx = w - 1 - oy; sy = h - 1 - ox; break;
                    case 4: sx = oy; sy = ox; break;
                    default: sx = ox; sy = oy; break;
                }
                out[oy * ow + ox] = src[(y0 + sy) * srcW + x0 + sx];
            }
        }
        return out;
    }

    public void copyArea(int xSrc, int ySrc, int width, int height, int xDest, int yDest, int anchor) {
        if (image == null) throw new IllegalStateException("copyArea no está permitido en la pantalla");
        xSrc += tx;
        ySrc += ty;
        if (xSrc < 0 || ySrc < 0 || xSrc + width > bw || ySrc + height > bh) {
            throw new IllegalArgumentException("Región fuera de la imagen");
        }
        if (width <= 0 || height <= 0) return;
        int[] tmp = new int[width * height];
        for (int j = 0; j < height; j++) System.arraycopy(buf, (ySrc + j) * bw + xSrc, tmp, j * width, width);
        int x = xDest + tx, y = yDest + ty;
        if (anchor == 0) anchor = TOP | LEFT;
        if ((anchor & HCENTER) != 0) x -= width / 2;
        else if ((anchor & RIGHT) != 0) x -= width;
        if ((anchor & VCENTER) != 0) y -= height / 2;
        else if ((anchor & BOTTOM) != 0) y -= height;
        int x1 = Math.max(x, ex1), x2 = Math.min(x + width, ex2);
        for (int py = Math.max(y, ey1); py < Math.min(y + height, ey2); py++) {
            if (x1 < x2) System.arraycopy(tmp, (py - y) * width + (x1 - x), buf, py * bw + x1, x2 - x1);
        }
    }

    public void drawRGB(int[] rgbData, int offset, int scanlength, int x, int y, int width, int height,
                        boolean processAlpha) {
        if (rgbData == null) throw new NullPointerException();
        if (width <= 0 || height <= 0) return;
        x += tx;
        y += ty;
        int x1 = Math.max(x, ex1), x2 = Math.min(x + width, ex2);
        int y1 = Math.max(y, ey1), y2 = Math.min(y + height, ey2);
        for (int py = y1; py < y2; py++) {
            int si = offset + (py - y) * scanlength + (x1 - x);
            int di = py * bw + x1;
            for (int px = x1; px < x2; px++, si++, di++) {
                int p = rgbData[si];
                if (processAlpha) blend(di, p);
                else buf[di] = p | 0xFF000000;
            }
        }
    }
}

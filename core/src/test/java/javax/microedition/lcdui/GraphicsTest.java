package javax.microedition.lcdui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GraphicsTest {
    private static int px(Image img, int x, int y) {
        int[] p = new int[1];
        img.getRGB(p, 0, 1, x, y, 1, 1);
        return p[0];
    }

    @Test
    void fillRectRespectsTranslateAndClip() {
        Image img = Image.createImage(10, 10);
        Graphics g = img.getGraphics();
        g.setColor(0xFF0000);
        g.translate(2, 2);
        g.setClip(0, 0, 3, 3);
        g.fillRect(-5, -5, 100, 100);
        assertEquals(0xFFFFFFFF, px(img, 1, 1));
        assertEquals(0xFFFF0000, px(img, 2, 2));
        assertEquals(0xFFFF0000, px(img, 4, 4));
        assertEquals(0xFFFFFFFF, px(img, 5, 5));
        assertEquals(0, g.getClipX());
        assertEquals(3, g.getClipWidth());
    }

    @Test
    void drawRectCoversWidthPlusOne() {
        Image img = Image.createImage(10, 10);
        Graphics g = img.getGraphics();
        g.setColor(0);
        g.drawRect(1, 1, 3, 3);
        assertEquals(0xFF000000, px(img, 1, 1));
        assertEquals(0xFF000000, px(img, 4, 4));
        assertEquals(0xFFFFFFFF, px(img, 2, 2));
        assertEquals(0xFFFFFFFF, px(img, 5, 5));
    }

    @Test
    void drawRegionRot90IsClockwise() {
        // a b       e c a
        // c d  -->  f d b
        // e f
        int a = 0xFF000001, b = 0xFF000002, c = 0xFF000003, d = 0xFF000004, e = 0xFF000005, f = 0xFF000006;
        Image src = Image.createRGBImage(new int[]{a, b, c, d, e, f}, 2, 3, true);
        Image dst = Image.createImage(3, 2);
        dst.getGraphics().drawRegion(src, 0, 0, 2, 3, 5 /* TRANS_ROT90 */, 0, 0, Graphics.TOP | Graphics.LEFT);
        assertEquals(e, px(dst, 0, 0));
        assertEquals(c, px(dst, 1, 0));
        assertEquals(a, px(dst, 2, 0));
        assertEquals(f, px(dst, 0, 1));
        assertEquals(b, px(dst, 2, 1));

        Image created = Image.createImage(src, 0, 0, 2, 3, 2 /* TRANS_MIRROR */);
        assertEquals(2, created.getWidth());
        assertEquals(b, px(created, 0, 0));
        assertEquals(e, px(created, 1, 2));
    }

    @Test
    void drawImageBlendsAlphaAndAnchors() {
        Image src = Image.createRGBImage(new int[]{0x80FF0000, 0x00000000}, 2, 1, true);
        Image dst = Image.createImage(4, 4);
        Graphics g = dst.getGraphics();
        g.setColor(0x0000FF);
        g.fillRect(0, 0, 4, 4);
        g.drawImage(src, 4, 4, Graphics.BOTTOM | Graphics.RIGHT);
        int p = px(dst, 2, 3);
        assertEquals(0xFF, p >>> 24);
        assertEquals(0x80, (p >> 16) & 0xFF, 1);
        assertEquals(0x7F, p & 0xFF, 1);
        assertEquals(0xFF0000FF, px(dst, 3, 3)); // píxel totalmente transparente
    }

    @Test
    void fillTriangleAndArcDrawSomething() {
        Image img = Image.createImage(20, 20);
        Graphics g = img.getGraphics();
        g.setColor(0);
        g.fillTriangle(0, 0, 19, 0, 0, 19);
        assertEquals(0xFF000000, px(img, 2, 2));
        assertEquals(0xFFFFFFFF, px(img, 18, 18));
        g.setColor(0x00FF00);
        g.fillArc(0, 0, 20, 20, 0, 90); // cuarto superior derecho
        assertEquals(0xFF00FF00, px(img, 15, 5));
        assertEquals(0xFFFFFFFF, px(img, 15, 15));
    }

    @Test
    void copyAreaOnlyOnImages() {
        Image img = Image.createImage(10, 10);
        Graphics g = img.getGraphics();
        g.setColor(0x123456);
        g.fillRect(0, 0, 2, 2);
        g.copyArea(0, 0, 2, 2, 5, 5, Graphics.TOP | Graphics.LEFT);
        assertEquals(0xFF123456, px(img, 6, 6));
    }
}

package javax.microedition.lcdui.game;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.LcduiAccess;

public class Sprite extends Layer {
    public static final int TRANS_NONE = 0, TRANS_ROT90 = 5, TRANS_ROT180 = 3, TRANS_ROT270 = 6,
            TRANS_MIRROR = 2, TRANS_MIRROR_ROT90 = 7, TRANS_MIRROR_ROT180 = 1, TRANS_MIRROR_ROT270 = 4;

    private Image image;
    private int frameW, frameH, rawFrames, perRow;
    private int[] sequence;
    private boolean customSequence;
    private int seqIndex;
    private int refX, refY;
    private int transform;
    private int colX, colY, colW, colH; // en coordenadas del fotograma sin transformar

    public Sprite(Image image) {
        this(image, image.getWidth(), image.getHeight());
    }

    public Sprite(Image image, int frameWidth, int frameHeight) {
        super(frameWidth, frameHeight);
        initImage(image, frameWidth, frameHeight);
        colX = colY = 0;
        colW = frameWidth;
        colH = frameHeight;
    }

    public Sprite(Sprite s) {
        super(s.width, s.height);
        image = s.image;
        frameW = s.frameW;
        frameH = s.frameH;
        rawFrames = s.rawFrames;
        perRow = s.perRow;
        sequence = s.sequence.clone();
        customSequence = s.customSequence;
        seqIndex = s.seqIndex;
        refX = s.refX;
        refY = s.refY;
        transform = s.transform;
        colX = s.colX;
        colY = s.colY;
        colW = s.colW;
        colH = s.colH;
        x = s.x;
        y = s.y;
        visible = s.visible;
    }

    private void initImage(Image img, int fw, int fh) {
        if (fw < 1 || fh < 1 || img.getWidth() % fw != 0 || img.getHeight() % fh != 0) {
            throw new IllegalArgumentException("Tamaño de fotograma no válido");
        }
        image = img;
        frameW = fw;
        frameH = fh;
        perRow = img.getWidth() / fw;
        rawFrames = perRow * (img.getHeight() / fh);
    }

    private void defaultSequence() {
        sequence = new int[rawFrames];
        for (int i = 0; i < rawFrames; i++) sequence[i] = i;
        customSequence = false;
    }

    private int[] seq() {
        if (sequence == null) defaultSequence();
        return sequence;
    }

    public void defineReferencePixel(int x, int y) {
        refX = x;
        refY = y;
    }

    public void setRefPixelPosition(int x, int y) {
        this.x = x - tx(refX, refY);
        this.y = y - ty(refX, refY);
    }

    public int getRefPixelX() {
        return x + tx(refX, refY);
    }

    public int getRefPixelY() {
        return y + ty(refX, refY);
    }

    public void setFrame(int sequenceIndex) {
        if (sequenceIndex < 0 || sequenceIndex >= seq().length) throw new IndexOutOfBoundsException();
        seqIndex = sequenceIndex;
    }

    public final int getFrame() {
        return seqIndex;
    }

    public int getRawFrameCount() {
        return rawFrames;
    }

    public int getFrameSequenceLength() {
        return seq().length;
    }

    public void nextFrame() {
        seqIndex = (seqIndex + 1) % seq().length;
    }

    public void prevFrame() {
        seqIndex = (seqIndex - 1 + seq().length) % seq().length;
    }

    public void setFrameSequence(int[] sequence) {
        if (sequence == null) {
            defaultSequence();
            seqIndex = 0;
            return;
        }
        if (sequence.length < 1) throw new IllegalArgumentException();
        for (int f : sequence) if (f < 0 || f >= rawFrames) throw new ArrayIndexOutOfBoundsException();
        this.sequence = sequence.clone();
        customSequence = true;
        seqIndex = 0;
    }

    public void setImage(Image img, int frameWidth, int frameHeight) {
        int oldRx = getRefPixelX(), oldRy = getRefPixelY();
        boolean sizeChanged = frameWidth != frameW || frameHeight != frameH;
        initImage(img, frameWidth, frameHeight);
        if (!customSequence || seq().length == 0 || maxIn(sequence) >= rawFrames) {
            defaultSequence();
            seqIndex = 0;
        }
        if (seqIndex >= seq().length) seqIndex = 0;
        if (sizeChanged) {
            colX = colY = 0;
            colW = frameWidth;
            colH = frameHeight;
            boolean swap = (transform & 4) != 0;
            setSize(swap ? frameHeight : frameWidth, swap ? frameWidth : frameHeight);
            setRefPixelPosition(oldRx, oldRy);
        }
    }

    private static int maxIn(int[] a) {
        int m = -1;
        for (int v : a) m = Math.max(m, v);
        return m;
    }

    public void defineCollisionRectangle(int x, int y, int width, int height) {
        if (width < 0 || height < 0) throw new IllegalArgumentException();
        colX = x;
        colY = y;
        colW = width;
        colH = height;
    }

    public void setTransform(int transform) {
        if (transform < 0 || transform > 7) throw new IllegalArgumentException();
        int rx = getRefPixelX(), ry = getRefPixelY();
        this.transform = transform;
        boolean swap = (transform & 4) != 0;
        setSize(swap ? frameH : frameW, swap ? frameW : frameH);
        setRefPixelPosition(rx, ry);
    }

    @Override
    public final void paint(Graphics g) {
        if (!visible) return;
        int f = seq()[seqIndex];
        g.drawRegion(image, (f % perRow) * frameW, (f / perRow) * frameH, frameW, frameH, transform,
                x, y, Graphics.TOP | Graphics.LEFT);
    }

    // ------------------------------------------------------------ transformaciones de puntos

    /** Coordenada X transformada de un punto (px, py) del fotograma. */
    private int tx(int px, int py) {
        switch (transform) {
            case TRANS_MIRROR: case TRANS_ROT180: return frameW - 1 - px;
            case TRANS_ROT90: case TRANS_MIRROR_ROT90: return frameH - 1 - py;
            case TRANS_ROT270: case TRANS_MIRROR_ROT270: return py;
            default: return px;
        }
    }

    private int ty(int px, int py) {
        switch (transform) {
            case TRANS_MIRROR_ROT180: case TRANS_ROT180: return frameH - 1 - py;
            case TRANS_ROT90: case TRANS_MIRROR_ROT270: return px;
            case TRANS_ROT270: case TRANS_MIRROR_ROT90: return frameW - 1 - px;
            default: return py;
        }
    }

    /** Rectángulo de colisión en coordenadas del mundo: {x1, y1, x2, y2} (x2/y2 exclusivos). */
    private int[] worldCollisionRect() {
        if (colW == 0 || colH == 0) return new int[]{0, 0, 0, 0};
        int ax = tx(colX, colY), ay = ty(colX, colY);
        int bx = tx(colX + colW - 1, colY + colH - 1), by = ty(colX + colW - 1, colY + colH - 1);
        return new int[]{x + Math.min(ax, bx), y + Math.min(ay, by), x + Math.max(ax, bx) + 1, y + Math.max(ay, by) + 1};
    }

    /** ¿El píxel del mundo (wx, wy) es opaco en este sprite (dentro de su rectángulo de colisión)? */
    private boolean opaqueAt(int wx, int wy) {
        int ox = wx - x, oy = wy - y;
        if (ox < 0 || oy < 0 || ox >= width || oy >= height) return false;
        int sx, sy;
        int w = frameW, h = frameH;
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
        if (sx < colX || sy < colY || sx >= colX + colW || sy >= colY + colH) return false;
        int f = seq()[seqIndex];
        int px = (f % perRow) * frameW + sx, py = (f / perRow) * frameH + sy;
        return (LcduiAccess.imageData(image)[py * image.getWidth() + px] >>> 24) != 0;
    }

    // ------------------------------------------------------------ colisiones

    public final boolean collidesWith(Sprite s, boolean pixelLevel) {
        if (!visible || !s.visible) return false;
        int[] a = worldCollisionRect(), b = s.worldCollisionRect();
        int x1 = Math.max(a[0], b[0]), y1 = Math.max(a[1], b[1]);
        int x2 = Math.min(a[2], b[2]), y2 = Math.min(a[3], b[3]);
        if (x1 >= x2 || y1 >= y2) return false;
        if (!pixelLevel) return true;
        for (int wy = y1; wy < y2; wy++) {
            for (int wx = x1; wx < x2; wx++) {
                if (opaqueAt(wx, wy) && s.opaqueAt(wx, wy)) return true;
            }
        }
        return false;
    }

    public final boolean collidesWith(TiledLayer t, boolean pixelLevel) {
        if (!visible || !t.visible) return false;
        int[] a = worldCollisionRect();
        int x1 = Math.max(a[0], t.x), y1 = Math.max(a[1], t.y);
        int x2 = Math.min(a[2], t.x + t.width), y2 = Math.min(a[3], t.y + t.height);
        if (x1 >= x2 || y1 >= y2) return false;
        int tw = t.getCellWidth(), th = t.getCellHeight();
        int perRowT = t.image.getWidth() / tw;
        int[] tdata = LcduiAccess.imageData(t.image);
        for (int wy = y1; wy < y2; wy++) {
            int row = (wy - t.y) / th;
            for (int wx = x1; wx < x2; wx++) {
                int col = (wx - t.x) / tw;
                int tile = t.resolvedTile(col, row);
                if (tile == 0) continue;
                if (!pixelLevel) return true;
                if (!opaqueAt(wx, wy)) continue;
                tile--;
                int px = (tile % perRowT) * tw + (wx - t.x) % tw;
                int py = (tile / perRowT) * th + (wy - t.y) % th;
                if ((tdata[py * t.image.getWidth() + px] >>> 24) != 0) return true;
            }
        }
        return false;
    }

    public final boolean collidesWith(Image img, int ix, int iy, boolean pixelLevel) {
        if (!visible) return false;
        int[] a = worldCollisionRect();
        int x1 = Math.max(a[0], ix), y1 = Math.max(a[1], iy);
        int x2 = Math.min(a[2], ix + img.getWidth()), y2 = Math.min(a[3], iy + img.getHeight());
        if (x1 >= x2 || y1 >= y2) return false;
        if (!pixelLevel) return true;
        int[] d = LcduiAccess.imageData(img);
        for (int wy = y1; wy < y2; wy++) {
            for (int wx = x1; wx < x2; wx++) {
                if (opaqueAt(wx, wy) && (d[(wy - iy) * img.getWidth() + (wx - ix)] >>> 24) != 0) return true;
            }
        }
        return false;
    }
}

package javax.microedition.lcdui.game;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

public class TiledLayer extends Layer {
    private final int rows, cols;
    private final int[] cells; // row * cols + col
    Image image;
    int tileW, tileH;
    private int numTiles;
    private int[] anim = new int[4];
    private int animCount;

    public TiledLayer(int columns, int rows, Image image, int tileWidth, int tileHeight) {
        super(columns * tileWidth, rows * tileHeight);
        if (columns < 1 || rows < 1 || tileWidth < 1 || tileHeight < 1) throw new IllegalArgumentException();
        checkTileset(image, tileWidth, tileHeight);
        this.cols = columns;
        this.rows = rows;
        this.cells = new int[columns * rows];
        this.image = image;
        this.tileW = tileWidth;
        this.tileH = tileHeight;
        this.numTiles = (image.getWidth() / tileWidth) * (image.getHeight() / tileHeight);
    }

    private static void checkTileset(Image image, int tw, int th) {
        if (image.getWidth() % tw != 0 || image.getHeight() % th != 0) {
            throw new IllegalArgumentException("El tamaño de la imagen no es múltiplo del tile");
        }
    }

    public int createAnimatedTile(int staticTileIndex) {
        if (staticTileIndex < 0 || staticTileIndex > numTiles) throw new IndexOutOfBoundsException();
        if (animCount == anim.length) {
            int[] n = new int[anim.length * 2];
            System.arraycopy(anim, 0, n, 0, anim.length);
            anim = n;
        }
        anim[animCount++] = staticTileIndex;
        return -animCount;
    }

    public void setAnimatedTile(int animatedTileIndex, int staticTileIndex) {
        int i = -animatedTileIndex - 1;
        if (i < 0 || i >= animCount) throw new IndexOutOfBoundsException();
        if (staticTileIndex < 0 || staticTileIndex > numTiles) throw new IndexOutOfBoundsException();
        anim[i] = staticTileIndex;
    }

    public int getAnimatedTile(int animatedTileIndex) {
        int i = -animatedTileIndex - 1;
        if (i < 0 || i >= animCount) throw new IndexOutOfBoundsException();
        return anim[i];
    }

    public void setCell(int col, int row, int tileIndex) {
        if (col < 0 || col >= cols || row < 0 || row >= rows) throw new IndexOutOfBoundsException();
        checkIndex(tileIndex);
        cells[row * cols + col] = tileIndex;
    }

    private void checkIndex(int t) {
        if (t > numTiles || (t < 0 && -t > animCount)) throw new IndexOutOfBoundsException("tile " + t);
    }

    public int getCell(int col, int row) {
        if (col < 0 || col >= cols || row < 0 || row >= rows) throw new IndexOutOfBoundsException();
        return cells[row * cols + col];
    }

    public void fillCells(int col, int row, int numCols, int numRows, int tileIndex) {
        if (numCols < 0 || numRows < 0) throw new IllegalArgumentException();
        if (col < 0 || row < 0 || col + numCols > cols || row + numRows > rows) throw new IndexOutOfBoundsException();
        checkIndex(tileIndex);
        for (int r = row; r < row + numRows; r++) {
            for (int c = col; c < col + numCols; c++) cells[r * cols + c] = tileIndex;
        }
    }

    public final int getCellWidth() {
        return tileW;
    }

    public final int getCellHeight() {
        return tileH;
    }

    public final int getColumns() {
        return cols;
    }

    public final int getRows() {
        return rows;
    }

    public void setStaticTileSet(Image image, int tileWidth, int tileHeight) {
        if (tileWidth < 1 || tileHeight < 1) throw new IllegalArgumentException();
        checkTileset(image, tileWidth, tileHeight);
        int n = (image.getWidth() / tileWidth) * (image.getHeight() / tileHeight);
        this.image = image;
        this.tileW = tileWidth;
        this.tileH = tileHeight;
        setSize(cols * tileWidth, rows * tileHeight);
        if (n < numTiles) {
            java.util.Arrays.fill(cells, 0);
            animCount = 0;
        }
        numTiles = n;
    }

    /** Índice de tile estático visible en la celda (resuelve animados), 0 = vacío. */
    int resolvedTile(int col, int row) {
        int t = cells[row * cols + col];
        if (t < 0) t = anim[-t - 1];
        return t;
    }

    @Override
    public final void paint(Graphics g) {
        if (!visible) return;
        int perRow = image.getWidth() / tileW;
        int cx = g.getClipX(), cy = g.getClipY();
        int c0 = Math.max(0, (cx - x) / tileW);
        int r0 = Math.max(0, (cy - y) / tileH);
        int c1 = Math.min(cols - 1, (cx + g.getClipWidth() - x) / tileW);
        int r1 = Math.min(rows - 1, (cy + g.getClipHeight() - y) / tileH);
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                int t = resolvedTile(c, r);
                if (t == 0) continue;
                t--;
                g.drawRegion(image, (t % perRow) * tileW, (t / perRow) * tileH, tileW, tileH, 0,
                        x + c * tileW, y + r * tileH, Graphics.TOP | Graphics.LEFT);
            }
        }
    }
}

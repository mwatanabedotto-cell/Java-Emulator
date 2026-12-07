package demo;

import java.io.IOException;
import java.util.Random;

import javax.microedition.lcdui.Command;
import javax.microedition.lcdui.CommandListener;
import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.game.GameCanvas;
import javax.microedition.lcdui.game.LayerManager;
import javax.microedition.lcdui.game.Sprite;
import javax.microedition.lcdui.game.TiledLayer;

class GameScreen extends GameCanvas implements Runnable, CommandListener {
    private static final int MAX_STARS = 6;
    private static final Command PAUSE = new Command("Pausa", Command.SCREEN, 1);
    private static final Command MENU = new Command("Menú", Command.BACK, 1);

    private final DemoMIDlet midlet;
    private final int difficulty;
    private final int shipSpeed;
    private final Random random = new Random();
    private final LayerManager layers = new LayerManager();
    private Sprite ship;
    private final Sprite[] stars = new Sprite[MAX_STARS];
    private final int[] starSpeed = new int[MAX_STARS];
    private TiledLayer background;
    private volatile boolean running;
    private volatile boolean paused;
    private Thread thread;
    private int score;
    private int lives = 3;
    private int frame;
    private int scrollY;

    GameScreen(DemoMIDlet midlet, int difficulty, int speed) {
        super(true);
        this.midlet = midlet;
        this.difficulty = difficulty;
        this.shipSpeed = 1 + speed;
        addCommand(PAUSE);
        addCommand(MENU);
        setCommandListener(this);
        try {
            Image shipImg = Image.createImage("/ship.png");
            Image starImg = Image.createImage("/star.png");
            Image tiles = Image.createImage("/tiles.png");
            int w = getWidth(), h = getHeight();
            ship = new Sprite(shipImg, 16, 16);
            ship.defineReferencePixel(8, 8);
            ship.setRefPixelPosition(w / 2, h - 14);
            layers.append(ship);
            for (int i = 0; i < MAX_STARS; i++) {
                stars[i] = new Sprite(starImg, 12, 12);
                stars[i].setVisible(false);
                layers.append(stars[i]);
            }
            int cols = w / 16 + 1, rows = h / 16 + 2;
            background = new TiledLayer(cols, rows * 2, tiles, 16, 16);
            // la mitad inferior repite la superior: así el desplazamiento vertical es continuo
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    int t = random.nextInt(5) == 0 ? 2 : 1;
                    background.setCell(c, r, t);
                    background.setCell(c, r + rows, t);
                }
            }
            layers.append(background);
        } catch (IOException e) {
            throw new RuntimeException("No se pudieron cargar las imágenes: " + e);
        }
    }

    void start() {
        running = true;
        thread = new Thread(this, "demo-game");
        thread.start();
    }

    void stop() {
        running = false;
    }

    public void commandAction(Command c, Displayable d) {
        if (c == PAUSE) {
            paused = !paused;
        } else if (c == MENU) {
            midlet.backToMenu();
        }
    }

    public void run() {
        Graphics g = getGraphics();
        while (running) {
            long t0 = System.currentTimeMillis();
            if (!paused) update();
            draw(g);
            flushGraphics();
            long dt = System.currentTimeMillis() - t0;
            try {
                Thread.sleep(Math.max(5, 40 - dt));
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private void update() {
        frame++;
        int w = getWidth(), h = getHeight();
        int keys = getKeyStates();
        if ((keys & LEFT_PRESSED) != 0) ship.move(-shipSpeed, 0);
        if ((keys & RIGHT_PRESSED) != 0) ship.move(shipSpeed, 0);
        if (ship.getX() < 0) ship.setPosition(0, ship.getY());
        if (ship.getX() > w - 16) ship.setPosition(w - 16, ship.getY());
        if (frame % 3 == 0) ship.nextFrame();

        scrollY = (scrollY + 1) % (background.getRows() / 2 * 16);
        int spawnEvery = 30 - difficulty * 8;
        if (frame % spawnEvery == 0) spawnStar(w);
        for (int i = 0; i < MAX_STARS; i++) {
            Sprite s = stars[i];
            if (!s.isVisible()) continue;
            s.move(0, starSpeed[i]);
            if (frame % 4 == 0) s.nextFrame();
            if (s.collidesWith(ship, true)) {
                s.setVisible(false);
                score += 10 * (difficulty + 1);
            } else if (s.getY() > h) {
                s.setVisible(false);
                if (--lives <= 0) {
                    running = false;
                    midlet.gameOver(score);
                    return;
                }
            }
        }
    }

    private void spawnStar(int w) {
        for (int i = 0; i < MAX_STARS; i++) {
            if (!stars[i].isVisible()) {
                stars[i].setPosition(random.nextInt(Math.max(1, w - 12)), -12);
                stars[i].setVisible(true);
                starSpeed[i] = 1 + difficulty + random.nextInt(2);
                return;
            }
        }
    }

    private void draw(Graphics g) {
        int w = getWidth(), h = getHeight();
        int rowsHalf = background.getRows() / 2 * 16;
        background.setPosition(0, scrollY - rowsHalf);
        layers.setViewWindow(0, 0, w, h);
        layers.paint(g, 0, 0);

        Font f = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        g.setFont(f);
        g.setColor(0xFFFFFF);
        g.drawString("Puntos: " + score, 4, 2, Graphics.TOP | Graphics.LEFT);
        for (int i = 0; i < lives; i++) {
            g.setColor(0xFF4060);
            g.fillArc(w - 14 - i * 12, 4, 9, 9, 0, 360);
        }
        if (paused) {
            g.setColor(0x000000);
            g.fillRect(w / 2 - 40, h / 2 - 12, 80, 24);
            g.setColor(0xFFFF00);
            g.drawRect(w / 2 - 40, h / 2 - 12, 79, 23);
            g.drawString("PAUSA", w / 2, h / 2, Graphics.BASELINE | Graphics.HCENTER);
        }
    }
}

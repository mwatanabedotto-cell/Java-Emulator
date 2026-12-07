package demo;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;

import javax.microedition.lcdui.Alert;
import javax.microedition.lcdui.AlertType;
import javax.microedition.lcdui.ChoiceGroup;
import javax.microedition.lcdui.Command;
import javax.microedition.lcdui.CommandListener;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.Form;
import javax.microedition.lcdui.Gauge;
import javax.microedition.lcdui.List;
import javax.microedition.lcdui.TextField;
import javax.microedition.midlet.MIDlet;
import javax.microedition.rms.RecordStore;

/**
 * Juego de demostración "Lluvia de estrellas": usa List, Form, Alert,
 * GameCanvas, Sprite, TiledLayer, LayerManager y RecordStore.
 */
public class DemoMIDlet extends MIDlet implements CommandListener {
    static final Command EXIT = new Command("Salir", Command.EXIT, 1);
    static final Command BACK = new Command("Atrás", Command.BACK, 1);

    private Display display;
    private List menu;
    private Form options;
    private ChoiceGroup difficulty;
    private Gauge speed;
    private TextField playerName;
    private GameScreen game;

    protected void startApp() {
        if (display == null) {
            display = Display.getDisplay(this);
            menu = new List("Lluvia de estrellas", List.IMPLICIT,
                    new String[]{"Jugar", "Récord", "Opciones", "Acerca de"}, null);
            menu.addCommand(EXIT);
            menu.setCommandListener(this);

            options = new Form("Opciones");
            playerName = new TextField("Nombre", "Jugador", 12, TextField.ANY);
            difficulty = new ChoiceGroup("Dificultad", ChoiceGroup.EXCLUSIVE,
                    new String[]{"Fácil", "Normal", "Difícil"}, null);
            difficulty.setSelectedIndex(1, true);
            speed = new Gauge("Velocidad de la nave", true, 5, 3);
            options.append(playerName);
            options.append(difficulty);
            options.append(speed);
            options.addCommand(BACK);
            options.setCommandListener(this);
        }
        display.setCurrent(game != null ? (Displayable) game : menu);
    }

    protected void pauseApp() {
        if (game != null) game.stop();
    }

    protected void destroyApp(boolean unconditional) {
        if (game != null) game.stop();
    }

    public void commandAction(Command c, Displayable d) {
        if (c == EXIT) {
            destroyApp(true);
            notifyDestroyed();
        } else if (d == menu && c == List.SELECT_COMMAND) {
            switch (menu.getSelectedIndex()) {
                case 0:
                    game = new GameScreen(this, difficulty.getSelectedIndex(), speed.getValue());
                    display.setCurrent(game);
                    game.start();
                    break;
                case 1: {
                    int[] best = new int[1];
                    String who = loadRecord(best);
                    Alert a = new Alert("Récord", who == null ? "Todavía no hay récord.\n¡Juega una partida!"
                            : who + ": " + best[0] + " puntos", null, AlertType.INFO);
                    a.setTimeout(Alert.FOREVER);
                    display.setCurrent(a, menu);
                    break;
                }
                case 2:
                    display.setCurrent(options);
                    break;
                default: {
                    Alert a = new Alert("Acerca de", "Demo de JEmu.\nMueve la nave con las flechas y atrapa las estrellas.",
                            null, AlertType.INFO);
                    a.setTimeout(Alert.FOREVER);
                    display.setCurrent(a, menu);
                }
            }
        } else if (c == BACK) {
            display.setCurrent(menu);
        }
    }

    void backToMenu() {
        if (game != null) game.stop();
        game = null;
        display.setCurrent(menu);
    }

    void gameOver(int score) {
        game = null;
        int[] best = new int[1];
        String who = loadRecord(best);
        String msg = "Puntuación: " + score;
        if (who == null || score > best[0]) {
            saveRecord(playerName.getString(), score);
            msg += "\n¡Nuevo récord!";
        }
        Alert a = new Alert("Fin de la partida", msg, null, AlertType.CONFIRMATION);
        a.setTimeout(3000);
        display.setCurrent(a, menu);
    }

    private static String loadRecord(int[] scoreOut) {
        try {
            RecordStore rs = RecordStore.openRecordStore("records", true);
            try {
                if (rs.getNumRecords() == 0) return null;
                DataInputStream in = new DataInputStream(new ByteArrayInputStream(rs.getRecord(1)));
                String who = in.readUTF();
                scoreOut[0] = in.readInt();
                return who;
            } finally {
                rs.closeRecordStore();
            }
        } catch (Exception e) {
            return null;
        }
    }

    private static void saveRecord(String who, int score) {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bos);
            out.writeUTF(who);
            out.writeInt(score);
            byte[] data = bos.toByteArray();
            RecordStore rs = RecordStore.openRecordStore("records", true);
            if (rs.getNumRecords() == 0) rs.addRecord(data, 0, data.length);
            else rs.setRecord(1, data, 0, data.length);
            rs.closeRecordStore();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

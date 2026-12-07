package jemu.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.function.BooleanSupplier;

import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.Form;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.List;
import javax.microedition.lcdui.game.GameCanvas;
import javax.microedition.lcdui.game.Sprite;
import javax.microedition.rms.RecordEnumeration;
import javax.microedition.rms.RecordStore;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Ejecuta el MIDlet de ejemplo (sample/) dentro del emulador, sin ventana. */
class EmulatorIntegrationTest {
    private FakePlatform platform;
    private Emulator emu;

    private static void waitFor(String what, BooleanSupplier cond) throws InterruptedException {
        long end = System.currentTimeMillis() + 5000;
        while (!cond.getAsBoolean()) {
            if (System.currentTimeMillis() > end) throw new AssertionError("Tiempo agotado esperando: " + what);
            Thread.sleep(20);
        }
    }

    private void tap(int key) {
        emu.keyEvent(Emulator.KEY_PRESSED, key);
        emu.keyEvent(Emulator.KEY_RELEASED, key);
    }

    @BeforeEach
    void setUp() throws Exception {
        File jar = new File(System.getProperty("sample.jar"));
        assertTrue(jar.isFile(), "Falta el jar de ejemplo: " + jar);
        platform = new FakePlatform(Files.createTempDirectory("jemu-test").toFile());
        emu = new Emulator(platform, 176, 208);
        MidletSuite suite = MidletSuite.load(jar);
        assertEquals("Demo JEmu", suite.getName());
        assertEquals("demo.DemoMIDlet", suite.getMidlets().get(0).className);
        emu.start(suite, suite.getMidlets().get(0));
    }

    @AfterEach
    void tearDown() {
        emu.stop();
    }

    @Test
    void runsMenuGameAndForms() throws Exception {
        waitFor("menú", () -> emu.getDisplay() != null && emu.getDisplay().getCurrent() instanceof List
                && platform.frames.get() > 0);
        assertNull(platform.exitError);
        assertEquals("Demo JEmu", emu.getMidlet().getAppProperty("MIDlet-Name"));

        // "Jugar" → GameCanvas con su bucle llamando a flushGraphics()
        tap(Keys.FIRE);
        waitFor("partida", () -> emu.getDisplay().getCurrent() instanceof GameCanvas);
        int before = platform.frames.get();
        waitFor("fotogramas del juego", () -> platform.frames.get() > before + 10);
        // el fondo espacial es azul muy oscuro
        int[] fb = platform.lastFrame;
        int p = fb[100 * 176 + 88];
        assertTrue(((p >> 16) & 0xFF) < 80 && (p & 0xFF) < 120, "Color de fondo inesperado: " + Integer.toHexString(p));

        // la tecla de función derecha ("Menú", tipo BACK) vuelve al menú
        tap(Keys.SOFT_RIGHT);
        waitFor("volver al menú", () -> emu.getDisplay().getCurrent() instanceof List);

        // Opciones → Form; cambiar el nombre con la entrada de texto
        tap(Keys.DOWN);
        tap(Keys.DOWN);
        tap(Keys.FIRE);
        waitFor("opciones", () -> emu.getDisplay().getCurrent() instanceof Form);
        Form form = (Form) emu.getDisplay().getCurrent();
        platform.nextTextInput = "Ana";
        tap(Keys.FIRE); // el TextField es el primer ítem enfocado
        waitFor("texto", () -> "Ana".equals(((javax.microedition.lcdui.TextField) form.get(0)).getString()));
        tap(Keys.DOWN);
        tap(Keys.DOWN); // segunda opción dentro del ChoiceGroup
        tap(Keys.FIRE);
        javax.microedition.lcdui.ChoiceGroup cg = (javax.microedition.lcdui.ChoiceGroup) form.get(1);
        waitFor("selección", () -> cg.getSelectedIndex() == 2);
        tap(Keys.SOFT_RIGHT); // Atrás
        waitFor("menú otra vez", () -> emu.getDisplay().getCurrent() instanceof List);
    }

    @Test
    void recordStorePersists() throws Exception {
        waitFor("arranque", () -> emu.getMidlet() != null);
        RecordStore rs = RecordStore.openRecordStore("prueba", true);
        int id1 = rs.addRecord(new byte[]{1, 2, 3}, 0, 3);
        int id2 = rs.addRecord(new byte[]{9}, 0, 1);
        rs.setRecord(id1, new byte[]{7, 7}, 0, 2);
        rs.closeRecordStore();

        RecordStore again = RecordStore.openRecordStore("prueba", false);
        assertEquals(2, again.getNumRecords());
        assertArrayEquals(new byte[]{7, 7}, again.getRecord(id1));
        RecordEnumeration en = again.enumerateRecords(null, null, false);
        assertEquals(id1, en.nextRecordId());
        assertEquals(id2, en.nextRecordId());
        assertFalse(en.hasNextElement());
        again.deleteRecord(id2);
        assertEquals(1, again.getNumRecords());
        again.closeRecordStore();

        String[] names = RecordStore.listRecordStores();
        assertNotNull(names);
        assertTrue(java.util.Arrays.asList(names).contains("prueba"));
        RecordStore.deleteRecordStore("prueba");
    }

    @Test
    void spriteTransformsAndCollisions() throws Exception {
        waitFor("arranque", () -> emu.getMidlet() != null);
        // 4x2 con la mitad derecha transparente
        int o = 0xFF00FF00, t = 0;
        Image img = Image.createRGBImage(new int[]{o, o, t, t, o, o, t, t}, 4, 2, true);
        Sprite s = new Sprite(img);
        s.defineReferencePixel(0, 0);
        s.setRefPixelPosition(10, 10);
        assertEquals(10, s.getX());
        s.setTransform(Sprite.TRANS_ROT90); // 2x4 tras rotar
        assertEquals(2, s.getWidth());
        assertEquals(4, s.getHeight());
        assertEquals(10, s.getRefPixelX());
        assertEquals(10, s.getRefPixelY());

        Sprite a = new Sprite(img);
        Sprite b = new Sprite(img);
        a.setPosition(0, 0);
        b.setPosition(2, 0); // solapa sólo la parte transparente de 'a'
        assertTrue(a.collidesWith(b, false));
        assertFalse(a.collidesWith(b, true));
        b.setPosition(1, 0);
        assertTrue(a.collidesWith(b, true));
    }

    @Test
    void reportsMissingMidletClass() throws Exception {
        emu.stop();
        File jar = new File(System.getProperty("sample.jar"));
        MidletSuite suite = MidletSuite.load(jar);
        Emulator broken = new Emulator(platform, 128, 128);
        java.lang.reflect.Constructor<MidletSuite.Entry> c = null;
        // Entry no tiene constructor público: usamos reflexión para simular un manifiesto erróneo
        for (java.lang.reflect.Constructor<?> k : MidletSuite.Entry.class.getDeclaredConstructors()) {
            k.setAccessible(true);
            @SuppressWarnings("unchecked")
            java.lang.reflect.Constructor<MidletSuite.Entry> kk = (java.lang.reflect.Constructor<MidletSuite.Entry>) k;
            c = kk;
        }
        broken.start(suite, c.newInstance("X", "", "no.Existe"));
        waitFor("error", () -> platform.exited);
        assertTrue(platform.exitError instanceof ClassNotFoundException);
        broken.stop();
    }
}

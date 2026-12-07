# JEmu — emulador de juegos Java (J2ME) para PC y Android

JEmu ejecuta juegos y aplicaciones de móviles clásicos (`.jar` / `.jad`,
perfil **MIDP 2.0 / CLDC 1.1**) en un ordenador. Tiene implementación propia de
las APIs `javax.microedition.*`, de modo que el juego corre directamente sobre la
JVM del PC, sin firmware ni SDKs de terceros.

| Menú (List) | Partida (GameCanvas + Sprite + TiledLayer) | Opciones (Form) |
|---|---|---|
| ![menú](docs/menu.png) | ![juego](docs/game.png) | ![opciones](docs/options.png) |

## Requisitos

- Java 21 (JDK) para compilar. Para ejecutar basta el JRE 21.
- Gradle 8 (o abrir el proyecto en IntelliJ IDEA / Android Studio).

## Compilar y ejecutar

```bash
gradle build :desktop:fatJar
```

```bash
java -jar desktop/build/libs/jemu-desktop.jar mi_juego.jar
```

También puedes abrir el emulador sin argumentos y usar **Archivo → Abrir**, o
arrastrar el `.jar`/`.jad` a la ventana. Para probar con el juego de ejemplo
incluido:

```bash
java -jar desktop/build/libs/jemu-desktop.jar sample/build/libs/demo-midlet.jar
```

Opciones de línea de comandos:

| Opción | Descripción |
|---|---|
| `--size 240x320` | Resolución de la pantalla emulada (por defecto 240×320) |
| `--scale 2` | Zoom de la ventana (1–6) |
| `--no-aa` | Texto sin suavizado (aspecto más "pixelado") |
| `--mute` | Sin sonido |
| `--keys 1500:FIRE,300:DOWN` | Pulsaciones automáticas (espera en ms : tecla) |
| `--screenshot out.png --delay 3000` | Guarda una captura tras N ms y sale |

> Algunos `.jar` ofuscados no pasan el verificador de bytecode moderno. Si un
> juego falla con `VerifyError`, ejecútalo con
> `java -XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationRemote -jar ...`
> (el lanzador de `gradle :desktop:installDist` ya lo incluye).

## Controles

| PC | Teléfono |
|---|---|
| Flechas | Cruceta |
| Enter / Espacio | OK / disparo (tecla central) |
| F1 / Q | Tecla de función izquierda |
| F2 / E / Esc | Tecla de función derecha |
| 0–9 (y teclado numérico) | Teclas numéricas |
| `*` / Z  ·  `#` / X | Asterisco · Almohadilla |
| Retroceso | Borrar (C) |
| Ratón | Pantalla táctil; clic en la barra inferior = teclas de función |

Las partidas guardadas (RMS) se almacenan en `~/.jemu/rms/<juego>/`.

## Qué está implementado

- **MIDlet**: ciclo de vida, `getAppProperty` (manifiesto + JAD), `platformRequest`.
- **LCDUI bajo nivel**: `Canvas`, `Graphics` completo (líneas, rectángulos,
  rectángulos redondeados, arcos, triángulos, texto con anclas, `drawImage`,
  `drawRegion` con las 8 transformaciones, `drawRGB`, `copyArea`, recorte y
  traslación), `Image` (PNG/JPEG/GIF, mutables, RGB con alfa), `Font`.
- **LCDUI alto nivel**: `List`, `Form`, `Alert`, `TextBox`, `Ticker` e ítems
  `StringItem`, `ImageItem`, `TextField`, `ChoiceGroup`, `Gauge`, `DateField`,
  `Spacer`, `CustomItem`; comandos en las teclas de función con menú automático.
- **Game API**: `GameCanvas` (búfer fuera de pantalla, `getKeyStates`),
  `Sprite` (fotogramas, secuencias, píxel de referencia, transformaciones,
  colisiones por rectángulo y por píxel), `TiledLayer` (incl. tiles animados),
  `LayerManager`.
- **RMS**: `RecordStore` persistente con enumeraciones, filtros, comparadores
  y listeners.
- **MMAPI**: `Manager`/`Player` con MIDI y WAV reales en PC (otros formatos
  en silencio sin romper el juego), `VolumeControl`, `ToneControl`.
- **Nokia**: `FullCanvas`, `DirectUtils`, `DirectGraphics`, `DeviceControl`,
  `com.nokia.mid.sound.Sound`.
- **Red** (`javax.microedition.io.Connector`): presente para que los juegos
  carguen, pero responde "sin conexión".

### Limitaciones conocidas

- Juegos 3D (M3G / JSR-184), Bluetooth (JSR-82), archivos (JSR-75), SMS
  (JSR-120) y APIs propietarias de Siemens/Samsung/Motorola aún no están
  implementados: esos juegos mostrarán un error al iniciar.
- Formatos de audio AMR/MP3 se ignoran (el juego sigue sin sonido).

## Arquitectura

```
core/      Núcleo en Java puro (compilado a Java 8, sin AWT): las APIs
           javax.microedition.* y com.nokia.*, un rasterizador por software
           sobre un framebuffer ARGB y el runtime (carga del .jar, hilo de
           eventos, teclas). Pensado para reutilizarse tal cual en Android.
desktop/   Frontend para PC con Swing: ventana, teclado/ratón, fuentes con
           Java2D, decodificación de imágenes con ImageIO y audio con javax.sound.
sample/    Juego MIDlet original de demostración ("Lluvia de estrellas").
tools/     Script que genera los PNG del juego de ejemplo.
```

El núcleo solo depende de la interfaz `jemu.core.Platform` (decodificar
imágenes, rasterizar texto, mostrar el framebuffer, pedir texto, audio y
carpeta de guardado). Cada juego se carga con su propio `ClassLoader` y todos
los eventos (teclas, `paint()`, comandos, `callSerially`) se ejecutan en un
único hilo, igual que en un teléfono.

## Hoja de ruta: Android

El módulo Android implementará `Platform` con `BitmapFactory`, `Paint`/`Canvas`
de Android para el texto, una `SurfaceView` para mostrar el framebuffer y un
teclado virtual en pantalla. El núcleo no necesita cambios. Pendiente:

1. Módulo `android/` (Gradle + Android SDK) con `PlatformAndroid`.
2. Teclado virtual configurable y gestos táctiles.
3. Selector de archivos `.jar` desde el almacenamiento.
4. Cargar las clases del juego: Android no ejecuta bytecode `.class`
   directamente, así que hay que convertir el `.jar` a DEX en el dispositivo
   (con la librería D8 de Android) antes de cargarlo con `DexClassLoader`.

## Pruebas

```bash
gradle :core:test
```

Incluyen pruebas del rasterizador (transformaciones, alfa, recorte), de
`Sprite`, de `RecordStore` y una prueba de integración que ejecuta el juego de
ejemplo sin ventana y lo maneja con teclas (menú → partida → opciones).

package jemu.core;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

/** Un paquete J2ME: el .jar más, opcionalmente, su descriptor .jad. */
public final class MidletSuite {

    /** Una entrada "MIDlet-n: nombre, icono, clase". */
    public static final class Entry {
        public final String name;
        public final String icon;
        public final String className;

        Entry(String name, String icon, String className) {
            this.name = name;
            this.icon = icon;
            this.className = className;
        }

        @Override
        public String toString() {
            return name + " (" + className + ")";
        }
    }

    public final File jarFile;
    private final Map<String, String> properties;
    private final List<Entry> midlets;

    private MidletSuite(File jarFile, Map<String, String> properties, List<Entry> midlets) {
        this.jarFile = jarFile;
        this.properties = properties;
        this.midlets = midlets;
    }

    /** Abre un .jar o un .jad (en ese caso busca el .jar indicado en MIDlet-Jar-URL o con el mismo nombre). */
    public static MidletSuite load(File file) throws IOException {
        Map<String, String> props = new LinkedHashMap<>();
        File jar = file;
        Map<String, String> jad = null;
        if (file.getName().toLowerCase().endsWith(".jad")) {
            jad = parseJad(file);
            jar = findJarForJad(file, jad.get("MIDlet-Jar-URL"));
        }
        try (JarFile jf = new JarFile(jar)) {
            Manifest mf = jf.getManifest();
            if (mf != null) {
                for (Map.Entry<Object, Object> e : mf.getMainAttributes().entrySet()) {
                    props.put(((Attributes.Name) e.getKey()).toString(), String.valueOf(e.getValue()).trim());
                }
            }
        }
        // En MIDP los atributos del JAD tienen prioridad sobre el manifiesto.
        if (jad != null) props.putAll(jad);

        List<Entry> list = new ArrayList<>();
        for (int i = 1; props.containsKey("MIDlet-" + i); i++) {
            String[] parts = props.get("MIDlet-" + i).split(",", -1);
            if (parts.length >= 3) {
                list.add(new Entry(parts[0].trim(), parts[1].trim(), parts[2].trim()));
            }
        }
        if (list.isEmpty()) {
            throw new IOException("El archivo no declara ningún MIDlet (falta 'MIDlet-1' en el manifiesto): " + jar.getName());
        }
        return new MidletSuite(jar, props, list);
    }

    private static Map<String, String> parseJad(File jad) throws IOException {
        Map<String, String> map = new LinkedHashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(jad), StandardCharsets.UTF_8))) {
            String line;
            String lastKey = null;
            while ((line = r.readLine()) != null) {
                if (line.startsWith(" ") && lastKey != null) { // continuación
                    map.put(lastKey, map.get(lastKey) + line.substring(1));
                    continue;
                }
                int c = line.indexOf(':');
                if (c <= 0) continue;
                lastKey = line.substring(0, c).trim();
                map.put(lastKey, line.substring(c + 1).trim());
            }
        }
        return map;
    }

    private static File findJarForJad(File jad, String jarUrl) throws IOException {
        File dir = jad.getAbsoluteFile().getParentFile();
        if (jarUrl != null && !jarUrl.isEmpty()) {
            String name = jarUrl.substring(jarUrl.lastIndexOf('/') + 1);
            File f = new File(dir, name);
            if (f.isFile()) return f;
        }
        String base = jad.getName().substring(0, jad.getName().length() - 4);
        File f = new File(dir, base + ".jar");
        if (f.isFile()) return f;
        throw new IOException("No se encontró el .jar correspondiente a " + jad.getName());
    }

    public String getProperty(String key) {
        return properties.get(key);
    }

    public Map<String, String> getProperties() {
        return Collections.unmodifiableMap(properties);
    }

    public List<Entry> getMidlets() {
        return Collections.unmodifiableList(midlets);
    }

    public String getName() {
        String n = properties.get("MIDlet-Name");
        return n != null ? n : jarFile.getName();
    }

    /** Identificador seguro para usar como nombre de carpeta (RMS). */
    public String getStorageId() {
        String vendor = properties.get("MIDlet-Vendor");
        String id = getName() + (vendor != null ? "_" + vendor : "");
        return id.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}

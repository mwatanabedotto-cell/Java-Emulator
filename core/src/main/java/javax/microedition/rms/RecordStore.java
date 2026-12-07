package javax.microedition.rms;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Hashtable;
import java.util.TreeMap;
import java.util.Vector;

import jemu.core.Emulator;

/**
 * Almacén de registros persistente. Cada RecordStore se guarda en un archivo
 * dentro de la carpeta del juego (ver Emulator.getStorageDir()).
 */
public class RecordStore {
    public static final int AUTHMODE_PRIVATE = 0, AUTHMODE_ANY = 1;

    private static final int MAGIC = 0x4A524D53; // "JRMS"
    private static final long MAX_SIZE = 2L * 1024 * 1024;
    private static final Hashtable<String, RecordStore> open = new Hashtable<>();

    private final String name;
    private final File file;
    private final TreeMap<Integer, byte[]> records = new TreeMap<>();
    private final Vector<RecordListener> listeners = new Vector<>();
    private int nextId = 1;
    private int version;
    private long lastModified;
    private int openCount;
    private int authMode = AUTHMODE_PRIVATE;
    private boolean writable;

    private RecordStore(String name, File file) {
        this.name = name;
        this.file = file;
    }

    // ------------------------------------------------------------ archivos

    private static File dir() {
        return Emulator.get().getStorageDir();
    }

    private static String encode(String name) {
        StringBuffer b = new StringBuffer();
        try {
            for (byte x : name.getBytes("UTF-8")) {
                b.append(Character.forDigit((x >> 4) & 0xF, 16)).append(Character.forDigit(x & 0xF, 16));
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return b.append(".rms").toString();
    }

    private static String decode(String fileName) {
        String hex = fileName.substring(0, fileName.length() - 4);
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        }
        try {
            return new String(out, "UTF-8");
        } catch (IOException e) {
            return null;
        }
    }

    private void load() throws RecordStoreException {
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            if (in.readInt() != MAGIC) throw new RecordStoreException("Archivo RMS dañado: " + file);
            version = in.readInt();
            lastModified = in.readLong();
            nextId = in.readInt();
            authMode = in.readInt();
            writable = in.readBoolean();
            int n = in.readInt();
            for (int i = 0; i < n; i++) {
                int id = in.readInt();
                byte[] data = new byte[in.readInt()];
                in.readFully(data);
                records.put(id, data);
            }
        } catch (IOException e) {
            throw new RecordStoreException("No se pudo leer " + file + ": " + e);
        }
    }

    private void save() throws RecordStoreException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try {
            DataOutputStream out = new DataOutputStream(bos);
            out.writeInt(MAGIC);
            out.writeInt(version);
            out.writeLong(lastModified);
            out.writeInt(nextId);
            out.writeInt(authMode);
            out.writeBoolean(writable);
            out.writeInt(records.size());
            for (java.util.Map.Entry<Integer, byte[]> e : records.entrySet()) {
                out.writeInt(e.getKey());
                out.writeInt(e.getValue().length);
                out.write(e.getValue());
            }
            out.flush();
            File tmp = new File(file.getPath() + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                bos.writeTo(fos);
            }
            if (!tmp.renameTo(file)) {
                file.delete();
                if (!tmp.renameTo(file)) throw new IOException("rename");
            }
        } catch (IOException e) {
            throw new RecordStoreException("No se pudo guardar " + file + ": " + e);
        }
    }

    private void touch() throws RecordStoreException {
        version++;
        lastModified = System.currentTimeMillis();
        save();
    }

    // ------------------------------------------------------------ API estática

    public static RecordStore openRecordStore(String recordStoreName, boolean createIfNecessary)
            throws RecordStoreException, RecordStoreFullException, RecordStoreNotFoundException {
        if (recordStoreName == null) throw new NullPointerException();
        if (recordStoreName.length() < 1 || recordStoreName.length() > 32) {
            throw new IllegalArgumentException("Nombre de RecordStore no válido");
        }
        File f = new File(dir(), encode(recordStoreName));
        String key = f.getAbsolutePath();
        synchronized (open) {
            RecordStore rs = open.get(key);
            if (rs == null) {
                rs = new RecordStore(recordStoreName, f);
                if (f.isFile()) {
                    rs.load();
                } else {
                    if (!createIfNecessary) throw new RecordStoreNotFoundException(recordStoreName);
                    rs.lastModified = System.currentTimeMillis();
                    rs.save();
                }
                open.put(key, rs);
            }
            rs.openCount++;
            return rs;
        }
    }

    public static RecordStore openRecordStore(String recordStoreName, boolean createIfNecessary, int authmode,
                                              boolean writable) throws RecordStoreException {
        RecordStore rs = openRecordStore(recordStoreName, createIfNecessary);
        rs.authMode = authmode;
        rs.writable = writable;
        return rs;
    }

    public static RecordStore openRecordStore(String recordStoreName, String vendorName, String suiteName)
            throws RecordStoreException {
        return openRecordStore(recordStoreName, false);
    }

    public static void deleteRecordStore(String recordStoreName) throws RecordStoreException {
        File f = new File(dir(), encode(recordStoreName));
        synchronized (open) {
            RecordStore rs = open.get(f.getAbsolutePath());
            if (rs != null && rs.openCount > 0) throw new RecordStoreException("El RecordStore está abierto");
            open.remove(f.getAbsolutePath());
            if (!f.isFile()) throw new RecordStoreNotFoundException(recordStoreName);
            if (!f.delete()) throw new RecordStoreException("No se pudo borrar " + recordStoreName);
        }
    }

    public static String[] listRecordStores() {
        File[] files = dir().listFiles();
        Vector<String> names = new Vector<>();
        if (files != null) {
            for (File f : files) {
                if (f.getName().endsWith(".rms")) {
                    String n = decode(f.getName());
                    if (n != null) names.addElement(n);
                }
            }
        }
        if (names.isEmpty()) return null;
        String[] out = new String[names.size()];
        names.copyInto(out);
        return out;
    }

    // ------------------------------------------------------------ instancia

    private void checkOpen() throws RecordStoreNotOpenException {
        if (openCount <= 0) throw new RecordStoreNotOpenException(name);
    }

    public synchronized void setMode(int authmode, boolean writable) throws RecordStoreException {
        checkOpen();
        this.authMode = authmode;
        this.writable = writable;
        save();
    }

    public void closeRecordStore() throws RecordStoreNotOpenException, RecordStoreException {
        synchronized (open) {
            checkOpen();
            openCount--;
            if (openCount == 0) {
                listeners.removeAllElements();
                open.remove(file.getAbsolutePath());
            }
        }
    }

    public String getName() throws RecordStoreNotOpenException {
        checkOpen();
        return name;
    }

    public synchronized int getVersion() throws RecordStoreNotOpenException {
        checkOpen();
        return version;
    }

    public synchronized int getNumRecords() throws RecordStoreNotOpenException {
        checkOpen();
        return records.size();
    }

    public synchronized int getSize() throws RecordStoreNotOpenException {
        checkOpen();
        int s = 32;
        for (byte[] b : records.values()) s += b.length + 8;
        return s;
    }

    public synchronized int getSizeAvailable() throws RecordStoreNotOpenException {
        checkOpen();
        return (int) Math.max(0, MAX_SIZE - getSize());
    }

    public synchronized long getLastModified() throws RecordStoreNotOpenException {
        checkOpen();
        return lastModified;
    }

    public void addRecordListener(RecordListener listener) {
        if (listener != null && !listeners.contains(listener)) listeners.addElement(listener);
    }

    public void removeRecordListener(RecordListener listener) {
        listeners.removeElement(listener);
    }

    public synchronized int getNextRecordID() throws RecordStoreNotOpenException, RecordStoreException {
        checkOpen();
        return nextId;
    }

    public int addRecord(byte[] data, int offset, int numBytes)
            throws RecordStoreNotOpenException, RecordStoreException, RecordStoreFullException {
        int id;
        synchronized (this) {
            checkOpen();
            if (getSize() + numBytes > MAX_SIZE) throw new RecordStoreFullException();
            byte[] copy = new byte[numBytes];
            if (numBytes > 0) System.arraycopy(data, offset, copy, 0, numBytes);
            id = nextId++;
            records.put(id, copy);
            touch();
        }
        for (int i = 0; i < listeners.size(); i++) listeners.elementAt(i).recordAdded(this, id);
        return id;
    }

    public void deleteRecord(int recordId) throws RecordStoreNotOpenException, InvalidRecordIDException,
            RecordStoreException {
        synchronized (this) {
            checkOpen();
            if (records.remove(recordId) == null) throw new InvalidRecordIDException(String.valueOf(recordId));
            touch();
        }
        for (int i = 0; i < listeners.size(); i++) listeners.elementAt(i).recordDeleted(this, recordId);
    }

    public synchronized int getRecordSize(int recordId) throws RecordStoreNotOpenException, InvalidRecordIDException,
            RecordStoreException {
        checkOpen();
        byte[] r = records.get(recordId);
        if (r == null) throw new InvalidRecordIDException(String.valueOf(recordId));
        return r.length;
    }

    public synchronized int getRecord(int recordId, byte[] buffer, int offset)
            throws RecordStoreNotOpenException, InvalidRecordIDException, RecordStoreException {
        checkOpen();
        byte[] r = records.get(recordId);
        if (r == null) throw new InvalidRecordIDException(String.valueOf(recordId));
        System.arraycopy(r, 0, buffer, offset, r.length);
        return r.length;
    }

    public synchronized byte[] getRecord(int recordId) throws RecordStoreNotOpenException, InvalidRecordIDException,
            RecordStoreException {
        checkOpen();
        byte[] r = records.get(recordId);
        if (r == null) throw new InvalidRecordIDException(String.valueOf(recordId));
        return r.length == 0 ? null : r.clone();
    }

    public void setRecord(int recordId, byte[] newData, int offset, int numBytes)
            throws RecordStoreNotOpenException, InvalidRecordIDException, RecordStoreException,
            RecordStoreFullException {
        synchronized (this) {
            checkOpen();
            if (!records.containsKey(recordId)) throw new InvalidRecordIDException(String.valueOf(recordId));
            byte[] copy = new byte[numBytes];
            if (numBytes > 0) System.arraycopy(newData, offset, copy, 0, numBytes);
            records.put(recordId, copy);
            touch();
        }
        for (int i = 0; i < listeners.size(); i++) listeners.elementAt(i).recordChanged(this, recordId);
    }

    public RecordEnumeration enumerateRecords(RecordFilter filter, RecordComparator comparator, boolean keepUpdated)
            throws RecordStoreNotOpenException {
        checkOpen();
        return new Enumeration(filter, comparator, keepUpdated);
    }

    synchronized int[] snapshotIds() {
        int[] ids = new int[records.size()];
        int i = 0;
        for (Integer id : records.keySet()) ids[i++] = id;
        return ids;
    }

    synchronized byte[] rawRecord(int id) {
        return records.get(id);
    }

    // ------------------------------------------------------------ enumeración

    private final class Enumeration implements RecordEnumeration, RecordListener {
        private final RecordFilter filter;
        private final RecordComparator comparator;
        private boolean keep;
        private int[] ids = new int[0];
        private int cursor = -1;
        private boolean destroyed;

        Enumeration(RecordFilter filter, RecordComparator comparator, boolean keepUpdated) {
            this.filter = filter;
            this.comparator = comparator;
            rebuild();
            keepUpdated(keepUpdated);
        }

        private void check() {
            if (destroyed) throw new IllegalStateException("Enumeración destruida");
        }

        public int numRecords() {
            check();
            return ids.length;
        }

        public byte[] nextRecord() throws InvalidRecordIDException, RecordStoreNotOpenException, RecordStoreException {
            return getRecord(nextRecordId());
        }

        public int nextRecordId() throws InvalidRecordIDException {
            check();
            int i = cursor == -1 ? 0 : cursor + 1;
            if (i >= ids.length) throw new InvalidRecordIDException();
            cursor = i;
            return ids[i];
        }

        public byte[] previousRecord() throws InvalidRecordIDException, RecordStoreNotOpenException,
                RecordStoreException {
            return getRecord(previousRecordId());
        }

        public int previousRecordId() throws InvalidRecordIDException {
            check();
            int i = cursor == -1 ? ids.length - 1 : cursor - 1;
            if (i < 0) throw new InvalidRecordIDException();
            cursor = i;
            return ids[i];
        }

        public boolean hasNextElement() {
            check();
            return (cursor == -1 ? 0 : cursor + 1) < ids.length;
        }

        public boolean hasPreviousElement() {
            check();
            return (cursor == -1 ? ids.length - 1 : cursor - 1) >= 0;
        }

        public void reset() {
            check();
            cursor = -1;
        }

        public void rebuild() {
            check();
            int[] all = snapshotIds();
            Vector<Integer> v = new Vector<>();
            for (int id : all) {
                if (filter == null || filter.matches(rawRecord(id))) v.addElement(id);
            }
            if (comparator != null) {
                java.util.Collections.sort(v, new java.util.Comparator<Integer>() {
                    public int compare(Integer a, Integer b) {
                        return comparator.compare(rawRecord(a), rawRecord(b));
                    }
                });
            }
            ids = new int[v.size()];
            for (int i = 0; i < ids.length; i++) ids[i] = v.elementAt(i);
            if (cursor >= ids.length) cursor = ids.length - 1;
        }

        public void keepUpdated(boolean keepUpdated) {
            check();
            if (keepUpdated == keep) return;
            keep = keepUpdated;
            if (keep) {
                addRecordListener(this);
                rebuild();
            } else {
                removeRecordListener(this);
            }
        }

        public boolean isKeptUpdated() {
            check();
            return keep;
        }

        public void destroy() {
            check();
            removeRecordListener(this);
            destroyed = true;
        }

        public void recordAdded(RecordStore rs, int id) {
            rebuild();
        }

        public void recordChanged(RecordStore rs, int id) {
            rebuild();
        }

        public void recordDeleted(RecordStore rs, int id) {
            rebuild();
        }
    }
}

package javax.microedition.lcdui;

import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

import jemu.core.Emulator;
import jemu.core.TextInputCallback;

public class DateField extends Item {
    public static final int DATE = 1, TIME = 2, DATE_TIME = 3;

    private Date date;
    private int mode;
    private final TimeZone zone;

    public DateField(String label, int mode) {
        this(label, mode, null);
    }

    public DateField(String label, int mode, TimeZone timeZone) {
        super(label);
        setInputMode(mode);
        zone = timeZone != null ? timeZone : TimeZone.getDefault();
    }

    public Date getDate() {
        return date;
    }

    public void setDate(Date date) {
        this.date = date;
        repaintOwner();
    }

    public int getInputMode() {
        return mode;
    }

    public void setInputMode(int mode) {
        if (mode < DATE || mode > DATE_TIME) throw new IllegalArgumentException();
        this.mode = mode;
        repaintOwner();
    }

    private static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    private String format() {
        if (date == null) return mode == TIME ? "--:--" : mode == DATE ? "--/--/----" : "--/--/---- --:--";
        Calendar c = Calendar.getInstance(zone);
        c.setTime(date);
        String d = two(c.get(Calendar.DAY_OF_MONTH)) + "/" + two(c.get(Calendar.MONTH) + 1) + "/" + c.get(Calendar.YEAR);
        String t = two(c.get(Calendar.HOUR_OF_DAY)) + ":" + two(c.get(Calendar.MINUTE));
        return mode == DATE ? d : mode == TIME ? t : d + " " + t;
    }

    private Date parse(String s) {
        try {
            Calendar c = Calendar.getInstance(zone);
            c.clear();
            if (mode == TIME) c.set(1970, 0, 1);
            String[] parts = s.trim().split("[ /:]+");
            int i = 0;
            if (mode != TIME) {
                c.set(Integer.parseInt(parts[2]), Integer.parseInt(parts[1]) - 1, Integer.parseInt(parts[0]));
                i = 3;
            }
            if (mode != DATE) {
                c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(parts[i]));
                c.set(Calendar.MINUTE, Integer.parseInt(parts[i + 1]));
            }
            return c.getTime();
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    int contentHeight(int w) {
        return Font.getDefaultFont().getHeight() + 6;
    }

    @Override
    void paintContent(Graphics g, int x, int y, int w, boolean focused) {
        int h = contentHeight(w);
        g.setColor(focused ? Display.C_HL_BG : Display.C_BORDER);
        g.drawRect(x, y, w - 1, h - 2);
        g.setColor(Display.C_FG);
        g.setFont(Font.getDefaultFont());
        g.drawString(format(), x + 3, y + 2, Graphics.TOP | Graphics.LEFT);
    }

    @Override
    boolean drawsFocusBorder() {
        return false;
    }

    @Override
    boolean isFocusable() {
        return true;
    }

    @Override
    void activate() {
        final Emulator emu = Emulator.get();
        String hint = mode == TIME ? "HH:MM" : mode == DATE ? "DD/MM/AAAA" : "DD/MM/AAAA HH:MM";
        emu.platform.requestTextInput((label != null ? label + " " : "") + "(" + hint + ")",
                date != null ? format() : "", 20, TextField.ANY, new TextInputCallback() {
                    public void onTextInput(final String result) {
                        if (result == null) return;
                        final Date d = parse(result);
                        if (d == null) return;
                        emu.getEvents().post(new Runnable() {
                            public void run() {
                                setDate(d);
                                fireStateChanged();
                            }
                        });
                    }
                });
    }
}

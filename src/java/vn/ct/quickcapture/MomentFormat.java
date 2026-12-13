package vn.ct.quickcapture;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.IsoFields;

/**
 * Formats a date with moment.js format tokens (the syntax QuickAdd and
 * Obsidian use, e.g. "YYYY-MM-DD", "dddd, MMMM Do"). Supports the common
 * tokens and the "en" and "vi" moment locales.
 */
public final class MomentFormat {
    private MomentFormat() {}

    private static final String[] EN_MONTHS = {"January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"};
    private static final String[] EN_MONTHS_SHORT = {"Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
    // index 0 = Sunday, as in moment
    private static final String[] EN_DAYS = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    private static final String[] EN_DAYS_SHORT = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
    private static final String[] EN_DAYS_MIN = {"Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"};

    private static final String[] VI_MONTHS = {"tháng 1", "tháng 2", "tháng 3", "tháng 4", "tháng 5", "tháng 6",
            "tháng 7", "tháng 8", "tháng 9", "tháng 10", "tháng 11", "tháng 12"};
    private static final String[] VI_MONTHS_SHORT = {"Thg 01", "Thg 02", "Thg 03", "Thg 04", "Thg 05", "Thg 06",
            "Thg 07", "Thg 08", "Thg 09", "Thg 10", "Thg 11", "Thg 12"};
    private static final String[] VI_DAYS = {"chủ nhật", "thứ hai", "thứ ba", "thứ tư", "thứ năm", "thứ sáu", "thứ bảy"};
    private static final String[] VI_DAYS_SHORT = {"CN", "T2", "T3", "T4", "T5", "T6", "T7"};

    public static String format(ZonedDateTime t, String fmt, String locale) {
        boolean vi = "vi".equals(locale);
        StringBuilder out = new StringBuilder();
        int i = 0;
        int n = fmt.length();
        while (i < n) {
            char c = fmt.charAt(i);
            if (c == '[') {
                int end = fmt.indexOf(']', i + 1);
                if (end < 0) { out.append(fmt.substring(i + 1)); break; }
                out.append(fmt, i + 1, end);
                i = end + 1;
                continue;
            }
            String tok = matchToken(fmt, i);
            if (tok == null) { out.append(c); i++; continue; }
            out.append(render(t, tok, vi));
            i += tok.length();
        }
        return out.toString();
    }

    private static final String[] TOKENS = {
            "YYYYYY", "YYYY", "YY", "Y",
            "yyyy", "yyy", "yy", "yo", "y",
            "Qo", "Q",
            "MMMM", "MMM", "Mo", "MM", "M",
            "DDDD", "DDDo", "DDD", "Do", "DD", "D",
            "dddd", "ddd", "do", "dd", "d", "E", "e",
            "ww", "wo", "w", "WW", "Wo", "W",
            "gggg", "gg", "GGGG", "GG",
            "HH", "H", "hh", "h", "kk", "k",
            "mm", "m", "ss", "s", "SSS", "SS", "S",
            "A", "a", "ZZ", "Z", "X", "x"
    };

    private static String matchToken(String fmt, int i) {
        for (String t : TOKENS) {
            if (fmt.startsWith(t, i)) return t;
        }
        return null;
    }

    private static int eraYear(ZonedDateTime t) {
        return t.getYear() > 0 ? t.getYear() : 1 - t.getYear();
    }

    private static String pad(long v, int width) {
        String s = Long.toString(Math.abs(v));
        StringBuilder b = new StringBuilder();
        if (v < 0) b.append('-');
        for (int k = s.length(); k < width; k++) b.append('0');
        return b.append(s).toString();
    }

    private static String ordinal(long n, boolean vi) {
        if (vi) return Long.toString(n);
        long b = n % 10;
        String suf;
        if ((n % 100) / 10 == 1) suf = "th";
        else if (b == 1) suf = "st";
        else if (b == 2) suf = "nd";
        else if (b == 3) suf = "rd";
        else suf = "th";
        return n + suf;
    }

    /** moment dow index: 0 = Sunday */
    private static int dow(ZonedDateTime t) {
        return t.getDayOfWeek().getValue() % 7;
    }

    /** Locale week (en: week starts Sunday, doy 6; vi: ISO week). Returns {week, weekYear}. */
    private static int[] localeWeek(ZonedDateTime t, boolean vi) {
        LocalDate d = t.toLocalDate();
        if (vi) {
            return new int[]{d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), d.get(IsoFields.WEEK_BASED_YEAR)};
        }
        // en-US: dow = 0 (Sunday), doy = 6 → week containing Jan 1 is week 1.
        int year = d.getYear();
        LocalDate start = startOfWeekYear(year);
        if (d.isBefore(start)) {
            year -= 1;
            start = startOfWeekYear(year);
        } else {
            LocalDate next = startOfWeekYear(year + 1);
            if (!d.isBefore(next)) { year += 1; start = next; }
        }
        int week = (int) (ChronoUnit.DAYS.between(start, d) / 7) + 1;
        return new int[]{week, year};
    }

    private static LocalDate startOfWeekYear(int year) {
        LocalDate jan1 = LocalDate.of(year, 1, 1);
        int back = jan1.getDayOfWeek().getValue() % 7; // days since Sunday
        return jan1.minusDays(back);
    }

    private static String render(ZonedDateTime t, String tok, boolean vi) {
        switch (tok) {
            case "YYYYYY": return (t.getYear() >= 0 ? "+" : "-") + pad(Math.abs(t.getYear()), 6);
            case "YYYY": return pad(t.getYear(), 4);
            case "YY": return pad(t.getYear() % 100, 2);
            case "Y": return Integer.toString(t.getYear());
            // era year (moment 2.25+): QuickAdd users often write {{date:yyyy}}
            case "yyyy": return pad(eraYear(t), 4);
            case "yyy": return pad(eraYear(t), 3);
            case "yy": return pad(eraYear(t), 2);
            case "yo": return ordinal(eraYear(t), vi);
            case "y": return Integer.toString(eraYear(t));
            case "Q": return Integer.toString((t.getMonthValue() - 1) / 3 + 1);
            case "Qo": return ordinal((t.getMonthValue() - 1) / 3 + 1, vi);
            case "MMMM": return (vi ? VI_MONTHS : EN_MONTHS)[t.getMonthValue() - 1];
            case "MMM": return (vi ? VI_MONTHS_SHORT : EN_MONTHS_SHORT)[t.getMonthValue() - 1];
            case "Mo": return ordinal(t.getMonthValue(), vi);
            case "MM": return pad(t.getMonthValue(), 2);
            case "M": return Integer.toString(t.getMonthValue());
            case "DDDD": return pad(t.getDayOfYear(), 3);
            case "DDDo": return ordinal(t.getDayOfYear(), vi);
            case "DDD": return Integer.toString(t.getDayOfYear());
            case "Do": return ordinal(t.getDayOfMonth(), vi);
            case "DD": return pad(t.getDayOfMonth(), 2);
            case "D": return Integer.toString(t.getDayOfMonth());
            case "dddd": return (vi ? VI_DAYS : EN_DAYS)[dow(t)];
            case "ddd": return (vi ? VI_DAYS_SHORT : EN_DAYS_SHORT)[dow(t)];
            case "dd": return (vi ? VI_DAYS_SHORT : EN_DAYS_MIN)[dow(t)];
            case "do": return ordinal(dow(t), vi);
            case "d": return Integer.toString(dow(t));
            case "E": return Integer.toString(t.getDayOfWeek().getValue());
            case "e": return Integer.toString(vi ? t.getDayOfWeek().getValue() - 1 : dow(t));
            case "ww": return pad(localeWeek(t, vi)[0], 2);
            case "wo": return ordinal(localeWeek(t, vi)[0], vi);
            case "w": return Integer.toString(localeWeek(t, vi)[0]);
            case "WW": return pad(t.toLocalDate().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), 2);
            case "Wo": return ordinal(t.toLocalDate().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), vi);
            case "W": return Integer.toString(t.toLocalDate().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
            case "gggg": return pad(localeWeek(t, vi)[1], 4);
            case "gg": return pad(localeWeek(t, vi)[1] % 100, 2);
            case "GGGG": return pad(t.toLocalDate().get(IsoFields.WEEK_BASED_YEAR), 4);
            case "GG": return pad(t.toLocalDate().get(IsoFields.WEEK_BASED_YEAR) % 100, 2);
            case "HH": return pad(t.getHour(), 2);
            case "H": return Integer.toString(t.getHour());
            case "hh": return pad(h12(t), 2);
            case "h": return Integer.toString(h12(t));
            case "kk": return pad(t.getHour() == 0 ? 24 : t.getHour(), 2);
            case "k": return Integer.toString(t.getHour() == 0 ? 24 : t.getHour());
            case "mm": return pad(t.getMinute(), 2);
            case "m": return Integer.toString(t.getMinute());
            case "ss": return pad(t.getSecond(), 2);
            case "s": return Integer.toString(t.getSecond());
            case "SSS": return pad(t.getNano() / 1000000, 3);
            case "SS": return pad(t.getNano() / 10000000, 2);
            case "S": return Integer.toString(t.getNano() / 100000000);
            case "A": return vi ? (t.getHour() < 12 ? "SA" : "CH") : (t.getHour() < 12 ? "AM" : "PM");
            case "a": return vi ? (t.getHour() < 12 ? "sa" : "ch") : (t.getHour() < 12 ? "am" : "pm");
            case "Z": case "ZZ": {
                int secs = t.getOffset().getTotalSeconds();
                String sign = secs < 0 ? "-" : "+";
                secs = Math.abs(secs);
                String hh = pad(secs / 3600, 2), mm = pad((secs % 3600) / 60, 2);
                return tok.equals("Z") ? sign + hh + ":" + mm : sign + hh + mm;
            }
            case "X": return Long.toString(t.toEpochSecond());
            case "x": return Long.toString(t.toInstant().toEpochMilli());
            default: return tok;
        }
    }

    private static int h12(ZonedDateTime t) {
        int h = t.getHour() % 12;
        return h == 0 ? 12 : h;
    }

    public static ZonedDateTime now() {
        return ZonedDateTime.of(LocalDateTime.now(), ZoneId.systemDefault());
    }
}

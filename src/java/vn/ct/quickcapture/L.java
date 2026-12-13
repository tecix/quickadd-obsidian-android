package vn.ct.quickcapture;

/** App language. English is the default; Vietnamese is optional. */
final class L {
    private L() {}

    static volatile boolean vi;

    static void init(Prefs p) { vi = "vi".equals(p.uiLang()); }

    static String s(String en, String viText) { return vi ? viText : en; }
}

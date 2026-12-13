package vn.ct.quickcapture;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** All settings and caches, kept in one SharedPreferences file. */
public final class Prefs {
    public static final String MODE_AUTO = "auto";
    public static final String MODE_OBSIDIAN = "obsidian";
    /** Never open Obsidian: write what can be written, show a toast, never switch apps. */
    public static final String MODE_QUIET = "quiet";

    private final SharedPreferences sp;

    public Prefs(Context ctx) {
        sp = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE);
        L.vi = "vi".equals(sp.getString("ui_lang", "en"));
    }

    public Uri vaultTree() {
        String s = sp.getString("vault_tree", null);
        return s == null ? null : Uri.parse(s);
    }

    public void setVaultTree(Uri u) { sp.edit().putString("vault_tree", u == null ? null : u.toString()).apply(); }

    public String vaultName() { return sp.getString("vault_name", ""); }
    public void setVaultName(String n) { sp.edit().putString("vault_name", n.trim()).apply(); }

    public String configDir() {
        String s = sp.getString("config_dir", ".obsidian").trim();
        return s.isEmpty() ? ".obsidian" : s;
    }
    public void setConfigDir(String s) { sp.edit().putString("config_dir", s.trim()).apply(); }

    public String mode() { return sp.getString("mode", MODE_AUTO); }
    public void setMode(String m) { sp.edit().putString("mode", m).apply(); }

    public String dateLocale() { return sp.getString("date_locale", "en"); }
    public void setDateLocale(String l) { sp.edit().putString("date_locale", l).apply(); }

    /** App language: "en" (default) or "vi". */
    public String uiLang() { return sp.getString("ui_lang", "en"); }
    public void setUiLang(String l) { sp.edit().putString("ui_lang", l).apply(); }

    /** Follow Android's wallpaper (Material You) colours on Android 12+. */
    public boolean systemColors() { return sp.getBoolean("system_colors", true); }
    public void setSystemColors(boolean b) { sp.edit().putBoolean("system_colors", b).apply(); }

    public String lastChoiceId() { return sp.getString("last_choice", null); }
    public void setLastChoiceId(String id) { sp.edit().putString("last_choice", id).apply(); }

    public String draft() { return sp.getString("draft", ""); }
    public void setDraft(String d) { sp.edit().putString("draft", d).apply(); }

    public String manualChoices() { return sp.getString("manual_choices", ""); }
    public void setManualChoices(String s) { sp.edit().putString("manual_choices", s).apply(); }

    public String cachedDataJsonHash() { return sp.getString("data_hash", ""); }

    /** Recently used choice ids, newest first. */
    public List<String> recent() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("recent", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (JSONException ignored) { }
        return out;
    }

    public void pushRecent(String id) {
        List<String> r = recent();
        r.remove(id);
        r.add(0, id);
        while (r.size() > 8) r.remove(r.size() - 1);
        sp.edit().putString("recent", new JSONArray(r).toString()).apply();
    }

    /** Cached, flattened list of choices parsed from QuickAdd's data.json. */
    public List<Choice> choices() {
        List<Choice> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("choices", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(Choice.fromCache(a.getJSONObject(i)));
        } catch (JSONException ignored) { }
        for (String line : manualChoices().split("\n")) {
            String name = line.trim();
            if (!name.isEmpty()) out.add(Choice.manual(name));
        }
        return out;
    }

    public void setChoices(List<Choice> list, String hash) {
        JSONArray a = new JSONArray();
        for (Choice c : list) a.put(c.toCache());
        sp.edit().putString("choices", a.toString()).putString("data_hash", hash).apply();
    }

    public static Choice find(List<Choice> list, String id) {
        if (id == null) return null;
        for (Choice c : list) if (c.id.equals(id)) return c;
        return null;
    }

    static JSONObject safe(JSONObject o) { return o == null ? new JSONObject() : o; }
}

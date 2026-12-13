package vn.ct.quickcapture;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/** One QuickAdd choice (Capture, Template, Macro), flattened out of Multi folders. */
public final class Choice {
    public final String id;
    public final String name;
    public final String type;
    /** "Folder › Name" for choices inside a Multi. */
    public final String label;
    /** The choice's own settings from data.json (empty for manual choices). */
    public final JSONObject json;

    /** null when this choice can be written straight to the file, else why not. */
    public final String directBlocker;

    private Choice(String id, String name, String type, String label, JSONObject json) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.label = label;
        this.json = json;
        this.directBlocker = DirectCapture.blocker(this);
    }

    public boolean canWriteDirectly() { return directBlocker == null; }

    static Choice manual(String name) {
        return new Choice("manual:" + name, name, "Manual", name, new JSONObject());
    }

    static Choice fromCache(JSONObject o) throws JSONException {
        return new Choice(o.getString("id"), o.getString("name"), o.getString("type"),
                o.optString("label", o.getString("name")), o.optJSONObject("json"));
    }

    JSONObject toCache() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id).put("name", name).put("type", type).put("label", label).put("json", json);
        } catch (JSONException ignored) { }
        return o;
    }

    /** Parses QuickAdd's data.json into a flat list of runnable choices. */
    public static List<Choice> parseDataJson(String dataJson) throws JSONException {
        JSONObject root = new JSONObject(dataJson);
        JSONArray arr = root.optJSONArray("choices");
        List<Choice> out = new ArrayList<>();
        if (arr != null) walk(arr, "", out);
        return out;
    }

    private static void walk(JSONArray arr, String prefix, List<Choice> out) throws JSONException {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject c = arr.optJSONObject(i);
            if (c == null) continue;
            String type = c.optString("type", "");
            String name = c.optString("name", "").trim();
            if (name.isEmpty()) continue;
            if ("Multi".equals(type)) {
                JSONArray kids = c.optJSONArray("choices");
                if (kids != null) walk(kids, prefix + name + " › ", out);
                continue;
            }
            String id = c.optString("id", name);
            out.add(new Choice(id, name, type, prefix + name, c));
        }
    }

    public static String sha1(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Exception e) {
            return Integer.toString(s.hashCode());
        }
    }
}

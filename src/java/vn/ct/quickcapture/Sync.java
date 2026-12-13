package vn.ct.quickcapture;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.net.Uri;

import java.util.ArrayList;
import java.util.List;

/** Reloads QuickAdd choices from the vault and keeps launcher shortcuts in step. */
public final class Sync {
    private Sync() {}

    public static final String ACTION_CAPTURE = "vn.ct.quickcapture.CAPTURE";
    public static final String EXTRA_CHOICE = "choice_id";

    /**
     * Reads data.json from the vault. Returns true when the cached list changed.
     * Throws with a readable message when the file can't be read.
     */
    public static boolean reloadChoices(Context ctx, Prefs p) throws Exception {
        Vault v = Vault.open(ctx, p);
        if (v == null) throw new Exception(L.s("No vault folder picked yet.", "Chưa chọn thư mục vault."));
        String path = p.configDir() + "/plugins/quickadd/data.json";
        String json = v.readText(path);
        if (json == null) throw new Exception(L.s("Couldn't find ", "Không thấy ") + path + L.s(" in the vault.", " trong vault."));
        String hash = Choice.sha1(json);
        if (hash.equals(p.cachedDataJsonHash())) return false;
        List<Choice> list = Choice.parseDataJson(json);
        p.setChoices(list, hash);
        return true;
    }

    public static Intent captureIntent(Context ctx, String choiceId) {
        Intent i = new Intent(ACTION_CAPTURE);
        i.setClass(ctx, CaptureActivity.class);
        i.setData(Uri.parse("quickcapture://choice/" + Uri.encode(choiceId == null ? "" : choiceId)));
        if (choiceId != null) i.putExtra(EXTRA_CHOICE, choiceId);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return i;
    }

    private static ShortcutInfo shortcutFor(Context ctx, Choice c, int rank) {
        String label = c.name.length() > 24 ? c.name.substring(0, 24) : c.name;
        return new ShortcutInfo.Builder(ctx, "choice:" + c.id)
                .setShortLabel(label)
                .setLongLabel(c.label)
                .setIcon(Icon.createWithResource(ctx, R.drawable.ic_sc))
                .setIntent(captureIntent(ctx, c.id))
                .setRank(rank)
                .build();
    }

    /** Long-press on the app icon: the most recent choices plus Settings. */
    public static void updateDynamicShortcuts(Context ctx, Prefs p) {
        try {
            ShortcutManager sm = ctx.getSystemService(ShortcutManager.class);
            if (sm == null) return;
            List<Choice> all = p.choices();
            List<ShortcutInfo> list = new ArrayList<>();
            int max = Math.max(1, Math.min(4, sm.getMaxShortcutCountPerActivity()) - 1);
            List<String> ids = new ArrayList<>(p.recent());
            for (Choice c : all) if (!ids.contains(c.id)) ids.add(c.id);
            for (String id : ids) {
                if (list.size() >= max) break;
                Choice c = Prefs.find(all, id);
                if (c != null) list.add(shortcutFor(ctx, c, list.size()));
            }
            Intent s = new Intent("vn.ct.quickcapture.SETTINGS");
            s.setClass(ctx, SettingsActivity.class);
            list.add(new ShortcutInfo.Builder(ctx, "settings")
                    .setShortLabel(L.s("Settings", "Cài đặt"))
                    .setIcon(Icon.createWithResource(ctx, R.drawable.ic_settings))
                    .setIntent(s)
                    .setRank(list.size())
                    .build());
            sm.setDynamicShortcuts(list);
        } catch (Exception ignored) {
        }
    }

    /** Asks the launcher to pin a home-screen icon that opens capture with this choice. */
    public static boolean pin(Context ctx, Choice c) {
        ShortcutManager sm = ctx.getSystemService(ShortcutManager.class);
        if (sm == null || !sm.isRequestPinShortcutSupported()) return false;
        return sm.requestPinShortcut(shortcutFor(ctx, c, 0), null);
    }
}

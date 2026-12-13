package vn.ct.quickcapture;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Vault folder, how to send, and the list of QuickAdd choices with pin buttons. */
public class SettingsActivity extends Activity {
    private static final int REQ_TREE = 7;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private Prefs prefs;
    private Ui ui;
    private LinearLayout content;
    private TextView vaultPath;
    private EditText vaultName;
    private TextView choiceMsg;
    private LinearLayout choiceList;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        ui = new Ui(this);
        build();
        renderChoices();
        if (prefs.vaultTree() != null) reload(false);
    }

    private void build() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(ui.bg);
        getWindow().setStatusBarColor(ui.bg);
        getWindow().setNavigationBarColor(ui.bg);
        sv.setFitsSystemWindows(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(ui.dp(18), ui.dp(20), ui.dp(18), ui.dp(32));
        sv.addView(content);
        setContentView(sv);

        TextView h = ui.text("QuickAdd", 26, ui.text, true);
        content.addView(h);
        TextView sub = ui.text(L.s("Unofficial companion for the QuickAdd plugin. Capture ideas into your Obsidian vault with your QuickAdd choices.", "App đi kèm không chính thức cho plugin QuickAdd. Ghi ý tưởng vào vault Obsidian qua các choice của QuickAdd."), 14, ui.text2, false);
        sub.setPadding(0, ui.dp(4), 0, ui.dp(12));
        content.addView(sub);

        // --- Vault
        LinearLayout vaultCard = card("1. Vault");
        vaultPath = ui.text("", 14, ui.text, false);
        vaultCard.addView(vaultPath);
        TextView pick = ui.button(L.s("Pick vault folder", "Chọn thư mục vault"), true);
        pick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { pickVault(); }
        });
        vaultCard.addView(pick, wrapTop(10));
        vaultCard.addView(label(L.s("Vault name in Obsidian (to open the right vault)", "Tên vault trong Obsidian (để mở đúng vault)")), wrapTop(14));
        vaultName = field(prefs.vaultName(), "My Vault");
        vaultName.addTextChangedListener(new Watcher() {
            @Override
            public void afterTextChanged(Editable s) { prefs.setVaultName(s.toString()); }
        });
        vaultCard.addView(vaultName, matchTop(4));
        vaultCard.addView(label(L.s("Obsidian config folder", "Thư mục cấu hình Obsidian")), wrapTop(10));
        EditText cfg = field(prefs.configDir(), ".obsidian");
        cfg.addTextChangedListener(new Watcher() {
            @Override
            public void afterTextChanged(Editable s) { prefs.setConfigDir(s.toString()); }
        });
        vaultCard.addView(cfg, matchTop(4));
        updateVaultText();

        // --- Mode
        LinearLayout modeCard = card(L.s("2. Sending", "2. Cách gửi"));
        final TextView auto = option(L.s("⚡ Fastest (recommended)", "⚡ Nhanh nhất (khuyên dùng)"),
                L.s("Capture choices write straight to the file without opening Obsidian. Other choices open Obsidian so QuickAdd runs them.", "Choice Capture được ghi thẳng vào file, không mở Obsidian. Choice khác vẫn mở Obsidian để QuickAdd chạy."));
        final TextView always = option(L.s("↗ Always open Obsidian", "↗ Luôn mở Obsidian"),
                L.s("Every choice runs through QuickAdd inside Obsidian. Slower, but exactly like desktop.", "Mọi choice đều chạy bằng QuickAdd trong Obsidian. Chậm hơn nhưng giống hệt trên máy tính."));
        final TextView quiet = option(L.s("⊘ Never open Obsidian", "⊘ Không bao giờ mở Obsidian"),
                L.s("Writes straight to the file and shows a toast. A missing note is made from its template (Templater code isn't run). Choices only QuickAdd can run are not available.",
                        "Ghi thẳng vào file rồi báo bằng toast. Note chưa có sẽ được tạo từ template (code Templater không chạy). Choice chỉ QuickAdd chạy được sẽ không dùng được."));
        modeCard.addView(auto, matchTop(4));
        modeCard.addView(quiet, matchTop(8));
        modeCard.addView(always, matchTop(8));
        View.OnClickListener modeClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setMode(v == auto ? Prefs.MODE_AUTO : v == quiet ? Prefs.MODE_QUIET : Prefs.MODE_OBSIDIAN);
                styleOption(auto, Prefs.MODE_AUTO.equals(prefs.mode()));
                styleOption(quiet, Prefs.MODE_QUIET.equals(prefs.mode()));
                styleOption(always, Prefs.MODE_OBSIDIAN.equals(prefs.mode()));
                renderChoices();
            }
        };
        auto.setOnClickListener(modeClick);
        quiet.setOnClickListener(modeClick);
        always.setOnClickListener(modeClick);
        styleOption(auto, Prefs.MODE_AUTO.equals(prefs.mode()));
        styleOption(quiet, Prefs.MODE_QUIET.equals(prefs.mode()));
        styleOption(always, Prefs.MODE_OBSIDIAN.equals(prefs.mode()));


        // --- Language and look
        LinearLayout lookCard = card(L.s("3. Language and look", "3. Ngôn ngữ và giao diện"));
        lookCard.addView(label(L.s("App language", "Ngôn ngữ của app")));
        LinearLayout appLangRow = new LinearLayout(this);
        final TextView appEn = ui.button("English", false);
        final TextView appVi = ui.button("Tiếng Việt", false);
        appLangRow.addView(appEn);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.leftMargin = ui.dp(8);
        appLangRow.addView(appVi, alp);
        View.OnClickListener appLangClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String want = v == appVi ? "vi" : "en";
                if (want.equals(prefs.uiLang())) return;
                prefs.setUiLang(want);
                L.init(prefs);
                Sync.updateDynamicShortcuts(SettingsActivity.this, prefs);
                recreate();
            }
        };
        appEn.setOnClickListener(appLangClick);
        appVi.setOnClickListener(appLangClick);
        styleToggle(appEn, !"vi".equals(prefs.uiLang()));
        styleToggle(appVi, "vi".equals(prefs.uiLang()));
        lookCard.addView(appLangRow, wrapTop(6));

        lookCard.addView(label(L.s("Day and month names in {{DATE}} (match Obsidian's language)", "Ngôn ngữ tên ngày/tháng trong {{DATE}} (giống ngôn ngữ Obsidian)")), wrapTop(14));
        LinearLayout langRow = new LinearLayout(this);
        final TextView en = ui.button("English", false);
        final TextView vi = ui.button("Tiếng Việt", false);
        langRow.addView(en);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = ui.dp(8);
        langRow.addView(vi, lp);
        View.OnClickListener langClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setDateLocale(v == vi ? "vi" : "en");
                styleToggle(en, "en".equals(prefs.dateLocale()));
                styleToggle(vi, "vi".equals(prefs.dateLocale()));
            }
        };
        en.setOnClickListener(langClick);
        vi.setOnClickListener(langClick);
        styleToggle(en, "en".equals(prefs.dateLocale()));
        styleToggle(vi, "vi".equals(prefs.dateLocale()));
        lookCard.addView(langRow, wrapTop(6));

        if (Build.VERSION.SDK_INT >= 31) {
            final TextView colors = option(L.s("Use Android theme colours", "Dùng màu giao diện của Android"),
                    L.s("Follow the colours Android picks from your wallpaper. Turn off for QuickAdd purple.",
                            "Theo màu Android lấy từ hình nền. Tắt để dùng màu tím của app."));
            styleOption(colors, prefs.systemColors());
            colors.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.setSystemColors(!prefs.systemColors());
                    recreate();
                }
            });
            lookCard.addView(colors, matchTop(14));
        }

        // --- Choices
        LinearLayout chCard = card(L.s("4. QuickAdd choices", "4. Choices của QuickAdd"));
        choiceMsg = ui.text("", 13, ui.text2, false);
        chCard.addView(choiceMsg);
        TextView reloadBtn = ui.button(L.s("Reload from vault", "Tải lại từ vault"), false);
        reloadBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { reload(true); }
        });
        chCard.addView(reloadBtn, wrapTop(8));
        choiceList = new LinearLayout(this);
        choiceList.setOrientation(LinearLayout.VERTICAL);
        chCard.addView(choiceList, matchTop(8));
        chCard.addView(label(L.s("Manual choices (one name per line, for when data.json can't be read)", "Choice nhập tay (mỗi dòng một tên, dùng khi không đọc được data.json)")), wrapTop(14));
        EditText manual = field(prefs.manualChoices(), "Add a Task");
        manual.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        manual.setMinLines(2);
        manual.addTextChangedListener(new Watcher() {
            @Override
            public void afterTextChanged(Editable s) {
                prefs.setManualChoices(s.toString());
            }
        });
        chCard.addView(manual, matchTop(4));

        // --- Tips
        LinearLayout tips = card(L.s("5. Quick ways in", "5. Mở nhanh từ đâu"));
        tips.addView(ui.text(L.s(
                "• Tap the QuickAdd icon: the box opens with the keyboard up.\n"
                        + "• Long-press the icon: jump straight to a recent choice.\n"
                        + "• \"Pin\" on any choice: puts its own icon on your home screen.\n"
                        + "• Pull down the notification shade → edit Quick Settings → add the \"QuickAdd\" tile.\n"
                        + "• Share text from any app, or select text → \"Add to Obsidian\".\n"
                        + "• Hardware keyboard: Ctrl+Enter send, Ctrl+Shift+Enter send and keep open, Ctrl+1…9 pick a choice, Esc close.\n"
                        + "• Long-press Send: sends and keeps the box open for the next idea.",
                "• Bấm icon QuickAdd: mở ngay ô nhập, bàn phím bật sẵn.\n"
                        + "• Nhấn giữ icon: chọn thẳng choice dùng gần nhất.\n"
                        + "• Nút \"Ghim\" ở từng choice: tạo icon riêng trên màn hình chính.\n"
                        + "• Kéo thanh thông báo → sửa ô Cài đặt nhanh → thêm ô \"QuickAdd\".\n"
                        + "• Chia sẻ chữ từ app khác, hoặc bôi đen chữ → \"Ghi vào Obsidian\".\n"
                        + "• Bàn phím rời: Ctrl+Enter gửi, Ctrl+Shift+Enter gửi và viết tiếp, Ctrl+1…9 chọn choice, Esc đóng.\n"
                        + "• Nhấn giữ nút Gửi: gửi xong để ô nhập mở cho ý tiếp theo."),
                14, ui.text, false));

        TextView about = ui.text(L.s(
                "QuickAdd for Android is an unofficial companion app for the QuickAdd plugin for Obsidian. "
                        + "It is not affiliated with or endorsed by the plugin's author (github.com/chhoumann/quickadd) or by Obsidian.",
                "QuickAdd cho Android là app đi kèm không chính thức cho plugin QuickAdd của Obsidian. "
                        + "App không liên kết với tác giả plugin (github.com/chhoumann/quickadd) hay với Obsidian."),
                12, ui.text2, false);
        about.setPadding(ui.dp(4), ui.dp(16), ui.dp(4), 0);
        content.addView(about);
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(ui.round(ui.surface, 18));
        c.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(16));
        TextView t = ui.text(title, 16, ui.text, true);
        t.setPadding(0, 0, 0, ui.dp(8));
        c.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ui.dp(12);
        content.addView(c, lp);
        return c;
    }

    private TextView label(String s) { return ui.text(s, 13, ui.text2, false); }

    private EditText field(String value, String hint) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setHintTextColor(ui.text2);
        e.setTextColor(ui.text);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setSingleLine(true);
        e.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
        e.setBackground(ui.outlined(ui.surface2, ui.outline, 12));
        ui.tintCursor(e);
        return e;
    }

    private TextView option(String title, String desc) {
        TextView t = ui.text(title + "\n" + desc, 14, ui.text, false);
        t.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12));
        t.setClickable(true);
        return t;
    }

    private void styleOption(TextView t, boolean on) {
        t.setBackground(ui.ripple(on ? ui.outlined(ui.surface2, ui.accent, 14) : ui.outlined(ui.surface, ui.outline, 14)));
    }

    private void styleToggle(TextView t, boolean on) {
        t.setTextColor(on ? ui.onAccent : ui.accent);
        t.setBackground(ui.ripple(on ? ui.round(ui.accent, 21) : ui.outlined(ui.surface, ui.outline, 21)));
    }

    private LinearLayout.LayoutParams wrapTop(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ui.dp(top);
        return lp;
    }

    private LinearLayout.LayoutParams matchTop(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ui.dp(top);
        return lp;
    }

    private void updateVaultText() {
        Vault v = Vault.open(this, prefs);
        vaultPath.setText(v == null ? L.s("Not picked. Pick the vault's root folder (the one holding .obsidian), for example the folder Syncthing syncs.", "Chưa chọn. Chọn thư mục gốc của vault (thư mục chứa .obsidian), ví dụ thư mục mà Syncthing đồng bộ.")
                : L.s("Using: ", "Đang dùng: ") + v.rootPathForDisplay());
    }

    private void pickVault() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_TREE);
        } catch (Exception e) {
            Toast.makeText(this, L.s("This phone couldn't open the folder picker.", "Máy không mở được trình chọn thư mục."), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_TREE || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri tree = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(tree,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Exception ignored) { }
        prefs.setVaultTree(tree);
        Vault v = new Vault(this, tree);
        if (prefs.vaultName().isEmpty()) {
            String n = v.rootName();
            prefs.setVaultName(n);
            vaultName.setText(n);
        }
        updateVaultText();
        prefs.setChoices(new java.util.ArrayList<Choice>(), "");
        reload(true);
    }

    private void reload(final boolean loud) {
        choiceMsg.setText(L.s("Reading data.json…", "Đang đọc data.json…"));
        IO.execute(new Runnable() {
            @Override
            public void run() {
                String err = null;
                try {
                    Sync.reloadChoices(SettingsActivity.this, prefs);
                } catch (Exception e) {
                    err = e.getMessage();
                }
                final String fErr = err;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        renderChoices();
                        if (fErr != null) {
                            choiceMsg.setTextColor(ui.danger);
                            choiceMsg.setText(fErr);
                        } else if (loud) {
                            Toast.makeText(SettingsActivity.this, L.s("Choices loaded", "Đã tải choices"), Toast.LENGTH_SHORT).show();
                        }
                        Sync.updateDynamicShortcuts(getApplicationContext(), prefs);
                    }
                });
            }
        });
    }

    private void renderChoices() {
        choiceList.removeAllViews();
        List<Choice> list = prefs.choices();
        choiceMsg.setTextColor(ui.text2);
        choiceMsg.setText(list.isEmpty() ? L.s("No choices yet.", "Chưa có choice nào.") :
                list.size() + L.s(" choices. ⚡ = writes directly, ↗ = opens Obsidian, ⊘ = not available without Obsidian. Tap one to make it the default.", " choice. ⚡ = ghi thẳng, ↗ = mở Obsidian, ⊘ = không dùng được khi không mở Obsidian. Chạm để đặt làm mặc định."));
        boolean auto = !Prefs.MODE_OBSIDIAN.equals(prefs.mode());
        boolean quietMode = Prefs.MODE_QUIET.equals(prefs.mode());
        String last = prefs.lastChoiceId();
        for (final Choice c : list) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ui.dp(12), ui.dp(10), ui.dp(8), ui.dp(10));
            boolean isDefault = c.id.equals(last);
            row.setBackground(ui.ripple(isDefault ? ui.outlined(ui.surface2, ui.accent, 12) : ui.outlined(ui.surface, ui.outline, 12)));
            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.setLastChoiceId(c.id);
                    renderChoices();
                }
            });

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            boolean direct = auto && c.canWriteDirectly();
            texts.addView(ui.text((direct ? "⚡ " : (quietMode ? "⊘ " : "↗ ")) + c.label + (isDefault ? L.s("  · default", "  · mặc định") : ""), 15, ui.text, true));
            String detail = c.type;
            if (direct) detail += " → " + c.json.optString("captureTo", "");
            else if (c.directBlocker != null && auto) detail += " · " + c.directBlocker;
            texts.addView(ui.text(detail, 12, ui.text2, false));
            row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

            TextView pin = ui.button(L.s("Pin", "Ghim"), false);
            pin.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            pin.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
            pin.setMinHeight(ui.dp(34));
            pin.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!Sync.pin(SettingsActivity.this, c)) {
                        Toast.makeText(SettingsActivity.this, L.s("This launcher doesn't allow pinned shortcuts.", "Launcher này không cho ghim icon."), Toast.LENGTH_LONG).show();
                    }
                }
            });
            row.addView(pin);
            choiceList.addView(row, matchTop(6));
        }
    }

    private abstract static class Watcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
        @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
    }
}

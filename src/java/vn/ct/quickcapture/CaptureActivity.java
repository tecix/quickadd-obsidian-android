package vn.ct.quickcapture;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The quick capture sheet: opens with the keyboard up, one tap on a choice,
 * one tap (or Ctrl+Enter) to send.
 */
public class CaptureActivity extends Activity {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private Prefs prefs;
    private Ui ui;
    private EditText edit;
    private LinearLayout chipRow;
    private HorizontalScrollView chipScroll;
    private TextView status;
    private TextView send;
    private List<Choice> choices = new ArrayList<>();
    private final List<TextView> chips = new ArrayList<>();
    private Choice selected;
    private boolean sent;
    private boolean busy;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        ui = new Ui(this);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        buildUi();
        choices = prefs.choices();
        applyIntent(getIntent(), true);
        renderChips();
        refreshInBackground();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        sent = false;
        applyIntent(intent, false);
        renderChips();
    }

    @Override
    protected void onResume() {
        super.onResume();
        edit.requestFocus();
        edit.postDelayed(new Runnable() {
            @Override
            public void run() { showKeyboard(); }
        }, 60);
    }

    /**
     * Some launchers (Niagara, for one) keep window focus until their launch animation ends,
     * so a keyboard asked for in onResume is refused. Ask again once the sheet has focus.
     */
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !sent) showKeyboard();
    }

    private void showKeyboard() {
        if (!hasWindowFocus()) return;
        edit.requestFocus();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = edit.getWindowInsetsController();
            if (c != null) c.show(WindowInsets.Type.ime());
        }
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(edit, 0);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (!sent) prefs.setDraft(edit.getText().toString());
    }

    // ------------------------------------------------------------------ UI

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(ui.scrim);
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { finish(); }
        });

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(ui.roundTop(ui.surface, 24));
        card.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(12));
        card.setClickable(true); // swallow taps so they don't close the sheet
        card.setElevation(ui.dp(8));

        // grab handle
        View handle = new View(this);
        handle.setBackground(ui.round(ui.outline, 2));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ui.dp(36), ui.dp(4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = ui.dp(6);
        card.addView(handle, hp);

        // header: title + settings
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = ui.text(L.s("Capture to Obsidian", "Ghi nhanh vào Obsidian"), 13, ui.text2, true);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_settings);
        gear.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
        gear.setBackground(ui.ripple(ui.round(Color.TRANSPARENT, 20)));
        gear.setImageTintList(android.content.res.ColorStateList.valueOf(ui.accent));
        gear.setContentDescription(L.s("Settings", "Cài đặt"));
        gear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { openSettings(); }
        });
        header.addView(gear, new LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)));
        card.addView(header);

        edit = new EditText(this);
        edit.setHint(L.s("Idea, task, note…", "Ý tưởng, việc cần làm, ghi chú…"));
        edit.setHintTextColor(ui.text2);
        edit.setTextColor(ui.text);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        edit.setBackground(null);
        ui.tintCursor(edit);
        edit.setPadding(ui.dp(2), ui.dp(4), ui.dp(2), ui.dp(8));
        edit.setMinLines(2);
        edit.setMaxLines(9);
        edit.setGravity(Gravity.TOP | Gravity.START);
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        edit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { updateSendState(); }
        });
        card.addView(edit, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipScroll.addView(chipRow);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.topMargin = ui.dp(4);
        card.addView(chipScroll, cp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        status = ui.text("", 12, ui.text2, false);
        status.setMaxLines(2);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        sp.rightMargin = ui.dp(12);
        bottom.addView(status, sp);
        send = ui.button(L.s("Send", "Gửi"), true);
        send.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { submit(false); }
        });
        send.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                submit(true);
                return true;
            }
        });
        bottom.addView(send, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ui.dp(42)));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = ui.dp(10);
        card.addView(bottom, bp);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        root.addView(card, lp);
        setContentView(root);
    }

    private void applyIntent(Intent in, boolean first) {
        String incoming = null;
        if (in != null) {
            String action = in.getAction();
            if (Intent.ACTION_SEND.equals(action)) {
                CharSequence t = in.getCharSequenceExtra(Intent.EXTRA_TEXT);
                String subj = in.getStringExtra(Intent.EXTRA_SUBJECT);
                StringBuilder b = new StringBuilder();
                if (subj != null && !subj.trim().isEmpty() && (t == null || !t.toString().contains(subj))) {
                    b.append(subj.trim()).append(' ');
                }
                if (t != null) b.append(t);
                incoming = b.toString().trim();
            } else if (Intent.ACTION_PROCESS_TEXT.equals(action)) {
                CharSequence t = in.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
                if (t != null) incoming = t.toString().trim();
            }
        }
        if (incoming != null && !incoming.isEmpty()) {
            edit.setText(incoming);
        } else if (first) {
            edit.setText(prefs.draft());
        }
        edit.setSelection(edit.getText().length());

        String want = in == null ? null : in.getStringExtra(Sync.EXTRA_CHOICE);
        Choice c = Prefs.find(choices, want);
        if (c == null && selected != null) c = Prefs.find(choices, selected.id);
        if (c == null) c = Prefs.find(choices, prefs.lastChoiceId());
        if (c == null && !choices.isEmpty()) c = choices.get(0);
        selected = c;
    }

    private void renderChips() {
        chipRow.removeAllViews();
        chips.clear();
        if (choices.isEmpty()) {
            TextView t = ui.button(prefs.vaultTree() == null ? L.s("Pick your vault to start", "Chọn vault để bắt đầu") : L.s("No choices yet, open settings", "Chưa có choice, mở cài đặt"), false);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { openSettings(); }
            });
            chipRow.addView(t);
            updateStatus();
            updateSendState();
            return;
        }
        boolean auto = !Prefs.MODE_OBSIDIAN.equals(prefs.mode());
        for (int i = 0; i < choices.size(); i++) {
            final Choice c = choices.get(i);
            String mark = auto && c.canWriteDirectly() ? "⚡ " : (quiet() ? "⊘ " : "↗ ");
            TextView chip = ui.text(mark + c.name, 14, ui.text, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(ui.dp(14), ui.dp(8), ui.dp(14), ui.dp(8));
            chip.setSingleLine(true);
            chip.setClickable(true);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { select(c); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ui.dp(38));
            lp.rightMargin = ui.dp(8);
            chipRow.addView(chip, lp);
            chips.add(chip);
        }
        styleChips();
        updateStatus();
        updateSendState();
    }

    private void select(Choice c) {
        selected = c;
        styleChips();
        updateStatus();
    }

    private void styleChips() {
        for (int i = 0; i < chips.size(); i++) {
            TextView chip = chips.get(i);
            boolean on = selected != null && choices.get(i).id.equals(selected.id);
            chip.setTextColor(on ? ui.onAccent : ui.text);
            chip.setBackground(ui.ripple(on ? ui.round(ui.accent, 19) : ui.outlined(ui.surface2, ui.outline, 19)));
            if (on) {
                final View target = chip;
                chipScroll.post(new Runnable() {
                    @Override
                    public void run() {
                        int x = target.getLeft() - ui.dp(24);
                        chipScroll.smoothScrollTo(Math.max(0, x), 0);
                    }
                });
            }
        }
    }

    private void updateStatus() {
        status.setTextColor(ui.text2);
        if (selected == null) {
            status.setText(prefs.vaultTree() == null ? L.s("No vault picked yet.", "Chưa chọn vault.") : "");
            return;
        }
        if (useDirect(selected)) {
            String to = selected.json.optString("captureTo", "");
            status.setText(L.s("Writes straight to ", "Ghi thẳng → ") + to);
        } else if (quiet()) {
            status.setText(L.s("Can't add without Obsidian · ", "Không ghi được khi không mở Obsidian · ") + selected.directBlocker);
        } else {
            String why = selected.directBlocker;
            if (!Prefs.MODE_AUTO.equals(prefs.mode())) why = L.s("always-open-Obsidian mode", "chế độ luôn mở Obsidian");
            status.setText(L.s("Opens Obsidian so QuickAdd runs it", "Mở Obsidian để QuickAdd chạy") + (why == null ? "" : " · " + why));
        }
    }

    private void updateSendState() {
        boolean ok = !busy && selected != null && edit.getText().toString().trim().length() > 0;
        send.setAlpha(ok ? 1f : 0.45f);
    }

    private boolean quiet() { return Prefs.MODE_QUIET.equals(prefs.mode()); }

    private boolean useDirect(Choice c) {
        return !Prefs.MODE_OBSIDIAN.equals(prefs.mode()) && c.canWriteDirectly() && prefs.vaultTree() != null;
    }

    // ------------------------------------------------------------------ actions

    private void submit(final boolean keepOpen) {
        if (busy) return;
        final String value = edit.getText().toString().trim();
        if (value.isEmpty()) return;
        if (selected == null) { openSettings(); return; }
        final Choice c = selected;
        prefs.setLastChoiceId(c.id);
        prefs.pushRecent(c.id);

        if (!useDirect(c)) {
            if (quiet()) {
                notAdded(prefs.vaultTree() == null ? L.s("no vault picked", "chưa chọn vault") : c.directBlocker);
                return;
            }
            sendToObsidian(c, value);
            return;
        }
        busy = true;
        send.setText("…");
        updateSendState();
        IO.execute(new Runnable() {
            @Override
            public void run() {
                Vault v = Vault.open(CaptureActivity.this, prefs);
                final DirectCapture.Result r = DirectCapture.run(v, prefs.dateLocale(), c, value, quiet());
                main.post(new Runnable() {
                    @Override
                    public void run() { onDirectResult(c, value, r, keepOpen); }
                });
            }
        });
    }

    private void onDirectResult(Choice c, String value, DirectCapture.Result r, boolean keepOpen) {
        busy = false;
        send.setText(L.s("Send", "Gửi"));
        updateSendState();
        if (r.written) {
            toast(r.message, Toast.LENGTH_SHORT);
            afterSent(keepOpen);
        } else if (r.needObsidian && quiet()) {
            notAdded(r.message);
        } else if (r.needObsidian) {
            toast(L.s("Opening Obsidian: ", "Mở Obsidian: ") + r.message, Toast.LENGTH_SHORT);
            sendToObsidian(c, value);
        } else {
            status.setTextColor(ui.danger);
            status.setText(r.message);
        }
    }

    /** Quiet mode: nothing was written and Obsidian stays closed; the text stays in the box. */
    private void notAdded(String why) {
        String msg = L.s("Not added: ", "Chưa ghi: ") + why;
        toast(msg, Toast.LENGTH_LONG);
        status.setTextColor(ui.danger);
        status.setText(msg);
    }

    private void sendToObsidian(Choice c, String value) {
        String vaultName = prefs.vaultName();
        if (vaultName.isEmpty()) {
            Vault v = Vault.open(this, prefs);
            if (v != null) vaultName = v.rootName();
        }
        Intent i = new Intent(Intent.ACTION_VIEW, DirectCapture.obsidianUri(vaultName, c, value));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
            afterSent(false);
        } catch (ActivityNotFoundException e) {
            status.setTextColor(ui.danger);
            status.setText(L.s("Couldn't open Obsidian. Is it installed?", "Không mở được Obsidian. Máy đã cài Obsidian chưa?"));
        }
    }

    /** A plain Android toast, from the app context so it stays up after the sheet closes. */
    private void toast(String msg, int length) {
        Toast.makeText(getApplicationContext(), msg, length).show();
    }

    private void afterSent(boolean keepOpen) {
        prefs.setDraft("");
        Sync.updateDynamicShortcuts(getApplicationContext(), prefs);
        if (keepOpen) {
            edit.setText("");
            status.setTextColor(ui.text2);
            status.setText(L.s("Sent. Type the next one…", "Đã gửi. Viết tiếp ý sau…"));
            return;
        }
        sent = true;
        edit.setText("");
        finish();
        overridePendingTransition(0, android.R.anim.fade_out);
    }

    private void openSettings() {
        Intent i = new Intent(this, SettingsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        finish();
    }

    private void refreshInBackground() {
        if (prefs.vaultTree() == null) return;
        IO.execute(new Runnable() {
            @Override
            public void run() {
                boolean changed;
                try {
                    changed = Sync.reloadChoices(CaptureActivity.this, prefs);
                } catch (Exception e) {
                    return;
                }
                if (!changed) return;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        String keep = selected == null ? null : selected.id;
                        choices = prefs.choices();
                        selected = Prefs.find(choices, keep);
                        if (selected == null) selected = Prefs.find(choices, prefs.lastChoiceId());
                        if (selected == null && !choices.isEmpty()) selected = choices.get(0);
                        renderChips();
                        Sync.updateDynamicShortcuts(getApplicationContext(), prefs);
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------ keyboard

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            int k = e.getKeyCode();
            if (e.isCtrlPressed() && (k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                submit(e.isShiftPressed());
                return true;
            }
            if (e.isCtrlPressed() && k >= KeyEvent.KEYCODE_1 && k <= KeyEvent.KEYCODE_9) {
                int idx = k - KeyEvent.KEYCODE_1;
                if (idx < choices.size()) select(choices.get(idx));
                return true;
            }
            if (k == KeyEvent.KEYCODE_ESCAPE) {
                finish();
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }
}

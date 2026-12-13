package vn.ct.quickcapture;

import android.net.Uri;

import org.json.JSONObject;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runs a QuickAdd Capture choice without Obsidian: formats the text the way
 * QuickAdd does and writes it into the target note. It covers the common
 * settings (target file with date tokens, format, task, top/bottom,
 * insert after a line or heading, create file without template). Anything
 * else is left to QuickAdd itself through the obsidian:// link.
 *
 * Placement logic is ported from QuickAdd's captureChoiceFormatter,
 * insertionPositioning and getEndOfSection.
 */
public final class DirectCapture {
    private DirectCapture() {}

    /** Outcome of a capture attempt. */
    public static final class Result {
        public final boolean written;
        /** When true, hand the choice to Obsidian/QuickAdd instead. */
        public final boolean needObsidian;
        public final String message;
        public final String path;

        Result(boolean written, boolean needObsidian, String message, String path) {
            this.written = written;
            this.needObsidian = needObsidian;
            this.message = message;
            this.path = path;
        }

        static Result ok(String path, String msg) { return new Result(true, false, msg, path); }
        static Result obsidian(String why) { return new Result(false, true, why, null); }
        static Result error(String msg) { return new Result(false, false, msg, null); }
    }

    private static final Pattern TOKEN = Pattern.compile("\\{\\{([^{}]*)\\}\\}");
    private static final Pattern DATE_PLAIN = Pattern.compile("^date(\\+-?\\d+)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE_FMT = Pattern.compile("^date:([^}\\n\\r+]*)(\\+-?\\d+)?$", Pattern.CASE_INSENSITIVE);

    // ------------------------------------------------------------------
    // Which choices can be written directly

    /** null when the choice can be captured directly, otherwise a short reason (Vietnamese). */
    public static String blocker(Choice c) {
        if (!"Capture".equals(c.type)) {
            if ("Manual".equals(c.type)) return L.s("manual choice", "choice nhập tay");
            return L.s("a ", "choice loại ") + c.type + L.s(" choice needs QuickAdd to run", " cần QuickAdd chạy");
        }
        JSONObject j = c.json;
        if (j == null) return L.s("missing settings", "thiếu cấu hình");
        if (j.optBoolean("captureToActiveFile")) return L.s("writes to the active file", "ghi vào file đang mở");
        if (j.has("propertyCapture") && !j.isNull("propertyCapture")) return L.s("writes to a property", "ghi vào property");
        if (j.has("dateOrigin") && !j.isNull("dateOrigin")) return L.s("uses a custom date", "có chọn ngày riêng");
        String to = j.optString("captureTo", "").trim();
        if (to.isEmpty()) return L.s("no target file set", "chưa đặt file đích");
        if (to.endsWith("/")) return L.s("target is a folder (asks for a file)", "file đích là thư mục (phải chọn file)");
        if (to.startsWith("#")) return L.s("target picked by tag", "file đích theo tag");
        // QuickAdd saves captureToCanvasNodeId as "" on ordinary note captures: only a real node id means a canvas.
        if (to.toLowerCase(Locale.ROOT).endsWith(".canvas") || !j.optString("captureToCanvasNodeId", "").trim().isEmpty()) return L.s("writes to a canvas", "ghi vào canvas");
        JSONObject templater = j.optJSONObject("templater");
        if (templater != null && "wholeFile".equals(templater.optString("afterCapture"))) return L.s("runs Templater after capture", "chạy Templater sau khi ghi");

        boolean prepend = j.optBoolean("prepend");
        JSONObject ia = j.optJSONObject("insertAfter");
        boolean iaOn = ia != null && ia.optBoolean("enabled");
        JSONObject ib = j.optJSONObject("insertBefore");
        boolean ibOn = ib != null && ib.optBoolean("enabled");
        if (!prepend && iaOn) {
            if (ia.optBoolean("inline")) return L.s("inline insert", "chèn cùng dòng");
            if (ia.optBoolean("promptHeading")) return L.s("asks for a heading", "hỏi heading khi ghi");
            if (ia.optBoolean("createIfNotFound")) {
                String loc = ia.optString("createIfNotFoundLocation", "top");
                if (!"top".equals(loc) && !"bottom".equals(loc)) return L.s("creates the heading at ", "tạo heading ở vị trí ") + loc;
            }
            String why = templateBlocker(ia.optString("after", ""), false);
            if (why != null) return why;
        } else if (!prepend && ibOn) {
            return L.s("inserts before a line", "chèn trước dòng");
        }

        String why = templateBlocker(to, true);
        if (why != null) return why;
        JSONObject fmt = j.optJSONObject("format");
        if (fmt != null && fmt.optBoolean("enabled")) {
            why = templateBlocker(fmt.optString("format", ""), false);
            if (why != null) return why;
        }
        return null;
    }

    private static String templateBlocker(String s, boolean isPath) {
        if (s.contains("<%")) return L.s("uses Templater", "dùng Templater");
        Matcher m = TOKEN.matcher(s);
        while (m.find()) {
            String inner = m.group(1).trim();
            String low = inner.toLowerCase(Locale.ROOT);
            if (low.equals("value") || low.equals("name") || low.equals("time")
                    || low.equals("linebreak") || low.equals("cursor")) continue;
            if (low.equals("title")) {
                if (isPath) return L.s("uses {{TITLE}} in the path", "dùng {{TITLE}} trong đường dẫn");
                continue;
            }
            if (DATE_PLAIN.matcher(inner).matches() || DATE_FMT.matcher(inner).matches()) continue;
            return L.s("uses {{", "dùng {{") + inner + "}}";
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Running a capture

    public static Result run(Store vault, String locale, Choice c, String value) {
        return run(vault, locale, c, value, false);
    }

    /**
     * @param quiet "never open Obsidian" mode: a missing target note that QuickAdd would
     *              create from a template is created here from that template file instead.
     */
    public static Result run(Store vault, String locale, Choice c, String value, boolean quiet) {
        if (!c.canWriteDirectly()) return Result.obsidian(c.directBlocker);
        try {
            return runChecked(vault, locale, c, value, quiet);
        } catch (Exception e) {
            return Result.error(L.s("Write failed: ", "Lỗi khi ghi: ") + e.getMessage());
        }
    }

    private static Result runChecked(Store vault, String locale, Choice c, String value, boolean quiet) throws Exception {
        JSONObject j = c.json;
        ZonedDateTime now = MomentFormat.now();

        Ctx pathCtx = new Ctx(now, locale, value, null);
        String path = expand(j.optString("captureTo", "").trim(), pathCtx);
        path = Vault.normalize(path.trim());
        if (path.isEmpty()) return Result.obsidian(L.s("empty path", "đường dẫn trống"));
        if (!path.toLowerCase(Locale.ROOT).endsWith(".md")) path = path + ".md";
        String title = baseName(path);

        String file = vault.readText(path);
        boolean newFile = false;
        boolean templaterLeft = false;
        if (file == null) {
            JSONObject cf = j.optJSONObject("createFileIfItDoesntExist");
            boolean create = cf != null && cf.optBoolean("enabled");
            boolean withTemplate = cf != null && cf.optBoolean("createWithTemplate");
            if (!create) return Result.obsidian(L.s("no file ", "chưa có file ") + path);
            file = "";
            if (withTemplate) {
                if (!quiet) return Result.obsidian(L.s("file ", "file ") + path + L.s(" doesn't exist and needs a template", " chưa có, cần template để tạo"));
                String tplPath = Vault.normalize(cf.optString("template", "").trim());
                if (tplPath.isEmpty()) return Result.obsidian(L.s("no template set for ", "chưa đặt template cho ") + path);
                if (!tplPath.toLowerCase(Locale.ROOT).endsWith(".md")) tplPath = tplPath + ".md";
                String tpl = vault.readText(tplPath);
                if (tpl == null) return Result.obsidian(L.s("template not found: ", "không thấy template: ") + tplPath);
                // Fill the tokens QuickAdd and Obsidian's core templates share; Templater code is left as is.
                file = expand(tpl, new Ctx(now, locale, "", title)).replaceAll("(?i)\\{\\{CURSOR\\}\\}", "");
                templaterLeft = tpl.contains("<%");
            }
            newFile = true;
        }

        // The capture text, as QuickAdd builds it in getCaptureContent().
        JSONObject fmt = j.optJSONObject("format");
        String template = fmt != null && fmt.optBoolean("enabled") ? fmt.optString("format", "") : "{{value}}";
        boolean task = j.optBoolean("task");
        if (task) template = "- [ ] " + template + "\n";
        template = expandEscapes(template);

        Ctx ctx = new Ctx(now, locale, value, title);
        String payload;
        if (j.optBoolean("eachLine")) {
            List<String> entries = new ArrayList<>();
            for (String line : value.split("\\r\\n|\\r|\\n")) {
                String t = line.trim();
                if (t.isEmpty()) continue;
                entries.add(expand(template, new Ctx(now, locale, t, title)));
            }
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < entries.size(); i++) {
                String e = entries.get(i);
                b.append(e);
                if (i < entries.size() - 1 && !e.endsWith("\n")) b.append('\n');
            }
            payload = b.toString();
        } else {
            payload = expand(template, ctx);
        }
        payload = payload.replaceAll("(?i)\\{\\{CURSOR\\}\\}", "");
        if (isBlank(payload)) return Result.error(L.s("Nothing to write.", "Không có nội dung để ghi."));

        JSONObject ia = j.optJSONObject("insertAfter");
        String target = null;
        if (ia != null && ia.optBoolean("enabled")) {
            target = expand(expandEscapes(ia.optString("after", "")), ctx);
        }
        String[] placed = place(file, payload, j, target, task);
        if (placed[0] == null) return Result.error(placed[1].replace("{path}", path));
        String out = placed[0];
        String where = placed[1];

        vault.writeText(path, out);
        String msg = (newFile ? L.s("Created ", "Đã tạo ") : L.s("Added to ", "Đã ghi vào ")) + title + " (" + where + ")";
        if (templaterLeft) msg += L.s(". Templater code in the template was not run.", ". Code Templater trong template chưa được chạy.");
        return Result.ok(path, msg);
    }

    /**
     * Puts the formatted capture into the note text, the way QuickAdd does.
     * Returns {newContent, where}, or {null, errorMessage}.
     */
    static String[] place(String file, String payload, JSONObject j, String target, boolean task) {
        JSONObject ia = j.optJSONObject("insertAfter");
        if (j.optBoolean("prepend")) {
            return new String[]{withLastLineEnded(file) + payload, L.s("end of file", "cuối file")};
        }
        if (ia != null && ia.optBoolean("enabled")) {
            List<String> targetLines = toTargetLines(target);
            if (isBlankTarget(targetLines)) return new String[]{null, L.s("The 'insert after' line is empty.", "Dòng 'chèn sau' trống.")};
            String[] lines = file.split("\n", -1);
            int[] range = findInsertAfterRange(lines, targetLines);
            String out;
            if (range[0] == -1) {
                if (!ia.optBoolean("createIfNotFound")) {
                    return new String[]{null, L.s("Couldn't find '", "Không thấy dòng '") + target + L.s("' in {path}.", "' trong {path}.")};
                }
                String p2 = target + "\n" + payload;
                if ("bottom".equals(ia.optString("createIfNotFoundLocation", "top"))) {
                    String note = withLastLineEnded(file);
                    out = note + blockquoteSeparator(note, p2) + p2;
                } else {
                    out = insertAtNoteBodyStart(file, p2, true);
                }
            } else {
                int pos;
                if (ia.optBoolean("insertAtEnd")) {
                    pos = sectionEndPosition(lines, range[0], range[1],
                            ia.optBoolean("considerSubsections"), file, payload);
                } else {
                    pos = findInsertAfterPositionWithBlankLines(lines, range[1], file,
                            ia.optString("blankLineAfterMatchMode", "auto"));
                }
                out = insertTextAfterPositionInBody(payload, file, pos, task);
            }
            return new String[]{out, L.s("under '", "dưới '") + target.split("\n", 2)[0].trim() + "'"};
        }
        return new String[]{insertAtNoteBodyStart(file, payload, false), L.s("top of file", "đầu file")};
    }

    /** obsidian://quickadd link that runs the choice with the text as {{VALUE}}. */
    public static Uri obsidianUri(String vaultName, Choice c, String value) {
        StringBuilder b = new StringBuilder("obsidian://quickadd?");
        if (vaultName != null && !vaultName.isEmpty()) b.append("vault=").append(Uri.encode(vaultName)).append('&');
        b.append("choice=").append(Uri.encode(c.name));
        b.append("&value-value=").append(Uri.encode(value));
        return Uri.parse(b.toString());
    }

    // ------------------------------------------------------------------
    // Token expansion

    private static final class Ctx {
        final ZonedDateTime now;
        final String locale;
        final String value;
        final String title;

        Ctx(ZonedDateTime now, String locale, String value, String title) {
            this.now = now;
            this.locale = locale;
            this.value = value;
            this.title = title;
        }
    }

    /** One pass, so text inside {{VALUE}} is never expanded again. */
    private static String expand(String s, Ctx ctx) {
        Matcher m = TOKEN.matcher(s);
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (m.find()) {
            out.append(s, last, m.start());
            String inner = m.group(1).trim();
            String low = inner.toLowerCase(Locale.ROOT);
            String rep;
            Matcher dm;
            if (low.equals("value") || low.equals("name")) rep = ctx.value;
            else if (low.equals("time")) rep = MomentFormat.format(ctx.now, "HH:mm", ctx.locale);
            else if (low.equals("linebreak")) rep = "\n";
            else if (low.equals("cursor")) rep = "{{CURSOR}}";
            else if (low.equals("title")) rep = ctx.title == null ? "" : ctx.title;
            else if ((dm = DATE_PLAIN.matcher(inner)).matches()) {
                rep = MomentFormat.format(shift(ctx.now, dm.group(1)), "YYYY-MM-DD", ctx.locale);
            } else if ((dm = DATE_FMT.matcher(inner)).matches()) {
                String f = dm.group(1).trim();
                if (f.isEmpty()) f = "YYYY-MM-DD";
                rep = MomentFormat.format(shift(ctx.now, dm.group(2)), f, ctx.locale);
            } else rep = m.group(0);
            out.append(rep);
            last = m.end();
        }
        out.append(s.substring(last));
        return out.toString();
    }

    private static ZonedDateTime shift(ZonedDateTime t, String off) {
        if (off == null || off.isEmpty()) return t;
        try {
            return t.plusDays(Long.parseLong(off.substring(1)));
        } catch (NumberFormatException e) {
            return t;
        }
    }

    /** QuickAdd turns a typed "\n" in a format into a line break. */
    private static String expandEscapes(String s) {
        return s.replace("\\n", "\n");
    }

    private static String baseName(String path) {
        String n = path.substring(path.lastIndexOf('/') + 1);
        return n.toLowerCase(Locale.ROOT).endsWith(".md") ? n.substring(0, n.length() - 3) : n;
    }

    // ------------------------------------------------------------------
    // Placement (ported from QuickAdd)

    private static boolean isWs(char ch) {
        return Character.isWhitespace(ch) || ch == ' ' || ch == '﻿';
    }

    private static String trimStart(String s) {
        int i = 0;
        while (i < s.length() && isWs(s.charAt(i))) i++;
        return s.substring(i);
    }

    private static String trimEnd(String s) {
        int i = s.length();
        while (i > 0 && isWs(s.charAt(i - 1))) i--;
        return s.substring(0, i);
    }

    private static boolean isBlank(String s) {
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch != ' ' && ch != '\t' && ch != '\r' && ch != '\n' && ch != '\f' && ch != 0x0B) return false;
        }
        return true;
    }

    private static boolean onlyWs(String s) {
        for (int i = 0; i < s.length(); i++) if (!isWs(s.charAt(i))) return false;
        return true;
    }

    static List<String> toTargetLines(String expanded) {
        List<String> lines = new ArrayList<>();
        for (String l : expanded.split("\n", -1)) lines.add(l);
        while (lines.size() > 1 && lines.get(lines.size() - 1).trim().isEmpty()) lines.remove(lines.size() - 1);
        return lines;
    }

    static boolean isBlankTarget(List<String> t) {
        return t.isEmpty() || (t.size() == 1 && t.get(0).trim().isEmpty());
    }

    static int[] findInsertAfterRange(String[] lines, List<String> target) {
        if (target.size() <= 1) {
            int s = findSingleLineIndex(lines, target.isEmpty() ? "" : target.get(0));
            return new int[]{s, s};
        }
        int n = target.size();
        for (int i = 0; i + n <= lines.length; i++) {
            boolean ok = true;
            for (int k = 0; k < n; k++) {
                if (!trimEnd(lines[i + k]).equals(trimEnd(target.get(k)))) { ok = false; break; }
            }
            if (ok) return new int[]{i, i + n - 1};
        }
        return new int[]{-1, -1};
    }

    static int findSingleLineIndex(String[] lines, String rawTarget) {
        String target = trimEnd(rawTarget);
        int partial = -1;
        for (int i = 0; i < lines.length; i++) {
            String line = trimStart(lines[i]);
            if (line.equals(target)) return i;
            if (line.startsWith(target)) {
                if (onlyWs(line.substring(target.length()))) return i;
                if (partial == -1) partial = i;
                continue;
            }
            int idx = line.indexOf(target);
            if (idx != -1) {
                if (onlyWs(line.substring(idx + target.length()))) return i;
                if (partial == -1) partial = i;
            }
        }
        return partial;
    }

    private static final Pattern ATX = Pattern.compile("^ {0,3}(#{1,6})[ \\t]+.*$");
    private static final Pattern ATX_STRICT = Pattern.compile("^\\s{0,3}#{1,6}\\s+\\S.*");

    /** Heading lines as {line, level}, skipping frontmatter and code fences. */
    static List<int[]> headings(String[] lines) {
        List<int[]> out = new ArrayList<>();
        int i = 0;
        if (lines.length > 0 && trimEnd(lines[0]).equals("---")) {
            for (int k = 1; k < lines.length; k++) {
                String t = trimEnd(lines[k]);
                if (t.equals("---") || t.equals("...")) { i = k + 1; break; }
            }
        }
        String fence = null;
        for (; i < lines.length; i++) {
            String l = lines[i].replace("\r", "");
            String t = trimStart(l);
            if (fence != null) {
                if (t.startsWith(fence) && trimEnd(t.substring(fence.length())).replace(fence.substring(0, 1), "").isEmpty()) fence = null;
                continue;
            }
            if (t.startsWith("```") || t.startsWith("~~~")) {
                char fc = t.charAt(0);
                int len = 0;
                while (len < t.length() && t.charAt(len) == fc) len++;
                fence = t.substring(0, len);
                continue;
            }
            Matcher m = ATX.matcher(l);
            if (m.matches()) out.add(new int[]{i, m.group(1).length()});
        }
        return out;
    }

    static boolean anchorAllowsSubsections(boolean consider, String[] lines, int anchor) {
        if (!consider) return false;
        for (int[] h : headings(lines)) if (h[0] == anchor) return true;
        return false;
    }

    static int getEndOfSection(String[] lines, int targetLine, boolean considerSub) {
        List<int[]> hs = headings(lines);
        int[] target = null;
        for (int[] h : hs) if (h[0] == targetLine) { target = h; break; }
        if (target == null) {
            Integer nextHeading = null;
            for (int[] h : hs) if (h[0] > targetLine) { nextHeading = h[0]; break; }
            Integer nextBlank = null;
            for (int k = targetLine + 1; k < lines.length; k++) if (lines[k].trim().isEmpty()) { nextBlank = k; break; }
            int stop = Integer.MAX_VALUE;
            if (nextHeading != null) stop = Math.min(stop, nextHeading);
            if (nextBlank != null) stop = Math.min(stop, nextBlank);
            return stop != Integer.MAX_VALUE ? stop - 1 : lines.length - 1;
        }
        int sectionEnd = lines.length;
        for (int[] h : hs) {
            if (h[0] > target[0] && (!considerSub || h[1] <= target[1])) { sectionEnd = h[0]; break; }
        }
        int targetEnd = target[0];
        int end = sectionEnd - 1;
        while (end > targetEnd && lines[end].trim().isEmpty()) end--;
        if (end == 0 && lines.length > 1 && lines[1].trim().isEmpty()) return 1;
        return Math.max(end, targetEnd);
    }

    static int sectionEndPosition(String[] lines, int anchor, int lastAnchor, boolean considerSub,
                                  String fileContent, String text) {
        int end = getEndOfSection(lines, anchor, anchorAllowsSubsections(considerSub, lines, anchor));
        return findInsertAfterPositionAtSectionEnd(lines, Math.max(end, lastAnchor), fileContent, text);
    }

    static int findInsertAfterPositionAtSectionEnd(String[] lines, int sectionEnd, String fileContent, String text) {
        if (sectionEnd < 0) return sectionEnd;
        int position = sectionEnd;
        int i = sectionEnd + 1;
        while (i < lines.length && lines[i].trim().isEmpty()) { position = i; i++; }
        if (position == sectionEnd || i != lines.length) return sectionEnd;
        if (!text.endsWith("\n")) return sectionEnd;
        if (fileContent.endsWith("\n")) return Math.max(sectionEnd, position - 1);
        return position;
    }

    static int findInsertAfterPositionWithBlankLines(String[] lines, int match, String body, String mode) {
        if (match < 0) return match;
        String matchLine = match < lines.length ? lines[match] : "";
        boolean skip = "skip".equals(mode) || (!"none".equals(mode) && ATX_STRICT.matcher(matchLine).matches());
        if (!skip) return match;
        int scanLimit = body.endsWith("\n") ? Math.max(lines.length - 1, 0) : lines.length;
        int position = match;
        for (int i = match + 1; i < scanLimit; i++) {
            if (lines[i].trim().isEmpty()) { position = i; continue; }
            break;
        }
        return position;
    }

    static String insertTextAfterPositionInBody(String rawText, String body, int pos, boolean isTask) {
        String[] split = body.split("\n", -1);
        String pre = join(split, 0, Math.min(pos + 1, split.length));
        String post = join(split, Math.min(pos + 1, split.length), split.length);
        String lineBelow = pos + 1 < split.length ? split[pos + 1] : "";
        boolean trailingArtifact = body.endsWith("\n") && pos + 1 == split.length - 1;
        boolean blankBelow = pos + 1 < split.length && !trailingArtifact && lineBelow.trim().isEmpty();
        String text = isTask && rawText.endsWith("\n") && blankBelow ? rawText.substring(0, rawText.length() - 1) : rawText;
        String sep = !rawText.endsWith("\n") && post.length() > 0 ? "\n" : "";
        return pre + "\n" + text + sep + post;
    }

    private static String join(String[] a, int from, int to) {
        StringBuilder b = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (i > from) b.append('\n');
            b.append(a[i]);
        }
        return b.toString();
    }

    static String withLastLineEnded(String content) {
        return content.length() > 0 && !content.endsWith("\n") ? content + "\n" : content;
    }

    private static final Pattern BLOCKQUOTE = Pattern.compile("^ {0,3}>.*", Pattern.DOTALL);

    static String blockquoteSeparator(String above, String below) {
        String a = above.endsWith("\n") ? above.substring(0, above.length() - 1) : above;
        String lastAbove = a.substring(a.lastIndexOf('\n') + 1);
        int nl = below.indexOf('\n');
        String firstBelow = nl >= 0 ? below.substring(0, nl) : below;
        return BLOCKQUOTE.matcher(lastAbove).matches() && BLOCKQUOTE.matcher(firstBelow).matches() ? "\n" : "";
    }

    /** Offset where the note body starts (after YAML frontmatter), else 0. */
    static int bodyStartOffset(String content) {
        if (!(content.startsWith("---\n") || content.startsWith("---\r\n"))) return 0;
        int idx = content.indexOf('\n') + 1;
        while (idx <= content.length()) {
            int nl = content.indexOf('\n', idx);
            String line = nl < 0 ? content.substring(idx) : content.substring(idx, nl);
            if (trimEnd(line).equals("---")) return nl < 0 ? content.length() : nl + 1;
            if (nl < 0) break;
            idx = nl + 1;
        }
        return 0;
    }

    private static final Pattern LEADING_BLANK_LINE = Pattern.compile("^[^\\S\\r\\n]*\\r?\\n");

    static String insertAtNoteBodyStart(String content, String text, boolean separateBlockquotes) {
        if (text.isEmpty()) return content;
        int start = bodyStartOffset(content);
        if (start > 0 && !LEADING_BLANK_LINE.matcher(text).find()) {
            Matcher sep = LEADING_BLANK_LINE.matcher(content.substring(start));
            if (sep.find()) start += sep.end();
        }
        String head = content.substring(0, start);
        String rest = content.substring(start);
        boolean textStartsOnOwnLine = text.startsWith("\n") || text.startsWith("\r\n");
        String lead = head.length() > 0 && !head.endsWith("\n") && !textStartsOnOwnLine ? "\n" : "";
        String trail = rest.length() > 0 && !text.endsWith("\n") ? "\n" : "";
        String blank = separateBlockquotes ? blockquoteSeparator(text, rest) : "";
        return head + lead + text + trail + blank + rest;
    }
}

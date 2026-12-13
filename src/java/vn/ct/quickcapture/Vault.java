package vn.ct.quickcapture;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Reads and writes files inside the vault folder the user picked with the
 * system folder picker (Storage Access Framework), by vault-relative path.
 */
public final class Vault implements Store {
    private static final String EXTERNAL_STORAGE = "com.android.externalstorage.documents";

    private final ContentResolver cr;
    private final Uri tree;
    private final String rootDocId;
    private final boolean pathIds;

    public Vault(Context ctx, Uri tree) {
        this.cr = ctx.getContentResolver();
        this.tree = tree;
        this.rootDocId = DocumentsContract.getTreeDocumentId(tree);
        this.pathIds = EXTERNAL_STORAGE.equals(tree.getAuthority());
    }

    public static Vault open(Context ctx, Prefs p) {
        Uri t = p.vaultTree();
        return t == null ? null : new Vault(ctx, t);
    }

    /** Folder name of the vault root, e.g. "Notes". */
    public String rootName() {
        String id = rootDocId;
        int colon = id.lastIndexOf(':');
        String path = colon >= 0 ? id.substring(colon + 1) : id;
        int slash = path.lastIndexOf('/');
        String n = slash >= 0 ? path.substring(slash + 1) : path;
        if (!n.isEmpty()) return n;
        String dn = displayName(DocumentsContract.buildDocumentUriUsingTree(tree, rootDocId));
        return dn == null ? "" : dn;
    }

    public String rootPathForDisplay() {
        int colon = rootDocId.indexOf(':');
        if (colon < 0) return rootDocId;
        String vol = rootDocId.substring(0, colon);
        return ("primary".equals(vol) ? L.s("Internal storage", "Bộ nhớ máy") : vol) + "/" + rootDocId.substring(colon + 1);
    }

    /** Text of the file at the vault-relative path, or null if it doesn't exist. */
    public String readText(String relPath) throws IOException {
        String docId = resolve(relPath, false);
        if (docId == null) return null;
        Uri u = DocumentsContract.buildDocumentUriUsingTree(tree, docId);
        InputStream in;
        try {
            in = cr.openInputStream(u);
        } catch (FileNotFoundException e) {
            return null;
        }
        if (in == null) return null;
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            in.close();
        }
    }

    public boolean exists(String relPath) {
        return resolve(relPath, false) != null;
    }

    /** Writes (replaces) the file, creating it and its folders when needed. */
    public void writeText(String relPath, String content) throws IOException {
        String docId = resolve(relPath, true);
        if (docId == null) throw new IOException(L.s("Couldn't create ", "Không tạo được file ") + relPath);
        Uri u = DocumentsContract.buildDocumentUriUsingTree(tree, docId);
        ParcelFileDescriptor pfd = cr.openFileDescriptor(u, "rwt");
        if (pfd == null) throw new IOException(L.s("Couldn't open ", "Không mở được ") + relPath);
        try {
            FileOutputStream fos = new FileOutputStream(pfd.getFileDescriptor());
            fos.getChannel().truncate(0);
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            fos.flush();
            fos.getFD().sync();
            fos.close();
        } finally {
            pfd.close();
        }
    }

    // ---- path resolution ----

    private String resolve(String relPath, boolean create) {
        String[] parts = normalize(relPath).split("/");
        String cur = rootDocId;
        for (int i = 0; i < parts.length; i++) {
            String name = parts[i];
            if (name.isEmpty()) continue;
            boolean last = i == parts.length - 1;
            String child = findChild(cur, name);
            if (child == null) {
                if (!create) return null;
                try {
                    Uri parent = DocumentsContract.buildDocumentUriUsingTree(tree, cur);
                    Uri made = DocumentsContract.createDocument(cr, parent,
                            last ? "application/octet-stream" : DocumentsContract.Document.MIME_TYPE_DIR, name);
                    if (made == null) return null;
                    child = DocumentsContract.getDocumentId(made);
                } catch (Exception e) {
                    return null;
                }
            }
            cur = child;
        }
        return cur;
    }

    static String normalize(String p) {
        String s = p.replace('\\', '/');
        while (s.startsWith("/")) s = s.substring(1);
        while (s.contains("//")) s = s.replace("//", "/");
        return s;
    }

    private String findChild(String parentDocId, String name) {
        if (pathIds) {
            String id = parentDocId.endsWith(":") || parentDocId.endsWith("/")
                    ? parentDocId + name : parentDocId + "/" + name;
            return exists(DocumentsContract.buildDocumentUriUsingTree(tree, id)) ? id : null;
        }
        Uri kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDocId);
        Cursor c = null;
        try {
            c = cr.query(kids, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null);
            if (c == null) return null;
            while (c.moveToNext()) {
                if (name.equals(c.getString(1))) return c.getString(0);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return null;
    }

    private boolean exists(Uri doc) {
        Cursor c = null;
        try {
            c = cr.query(doc, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID}, null, null, null);
            return c != null && c.moveToFirst();
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.close();
        }
    }

    private String displayName(Uri doc) {
        Cursor c = null;
        try {
            c = cr.query(doc, new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return null;
    }
}

package vn.ct.quickcapture;

import java.io.IOException;

/** Vault-relative text file access (the vault folder, or an in-memory copy in tests). */
public interface Store {
    /** File text, or null when the file doesn't exist. */
    String readText(String relPath) throws IOException;

    /** Replaces the file, creating it and its folders when needed. */
    void writeText(String relPath, String content) throws IOException;
}

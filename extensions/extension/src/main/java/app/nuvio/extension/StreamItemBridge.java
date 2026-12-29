package app.nuvio.extension;

/**
 * Implemented at patch time on Nuvio's obfuscated StreamItem class via Morphe's addPatchInterface().
 */
public interface StreamItemBridge {
    /** Concatenated name, title, description, and filename for text matching. */
    String patch_getSearchText();

    /** Best known file size in bytes (cachedSize > videoSize), or -1 if unknown. */
    long patch_getSizeBytes();

    /** True when debridCacheStatus.state == CACHED. */
    boolean patch_isCachedDebrid();
}

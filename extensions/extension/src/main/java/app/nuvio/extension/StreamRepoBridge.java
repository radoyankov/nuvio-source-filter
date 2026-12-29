package app.nuvio.extension;

/**
 * Implemented at patch time on Nuvio's obfuscated StreamsRepository singleton via Morphe's addPatchInterface().
 */
public interface StreamRepoBridge {
    /** Triggers a StreamsUiState emission so Compose immediately recomposes the filtered list. */
    void patch_refreshStreams();
}

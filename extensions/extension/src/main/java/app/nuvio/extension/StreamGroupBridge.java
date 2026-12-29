package app.nuvio.extension;

import java.util.List;

/**
 * Implemented at patch time on Nuvio's obfuscated AddonStreamGroup class via Morphe's addPatchInterface().
 */
public interface StreamGroupBridge {
    /** Returns the group's stream list. */
    List<?> patch_getStreams();

    /** Returns a copy of this group with the given stream list. */
    Object patch_withStreams(List<?> streams);
}

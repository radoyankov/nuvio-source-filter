package app.morphe.patches.nuvio.streamfilter

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.fingerprint

internal val streamListFingerprint = fingerprint {
    returns("V")
    strings("2160p", "1080p")
}

@Suppress("unused")
val streamFilterPatch = bytecodePatch(
    name = "Stream filter",
    description = "Adds on-the-fly resolution and file size filtering to the stream selection screen."
) {
    compatibleWith("com.nuvio.app")
    execute {
        val method = streamListFingerprint.method
        method.addInstructions(0, """
            invoke-static { p1 }, Lapp/morphe/extension/nuvio/StreamFilterHelper;->matchesFilter(Ljava/lang/String;)Z
            move-result v0
            if-nez v0, :cond_keep
            return-void
            :cond_keep
            nop
        """.trimIndent())
    }
}

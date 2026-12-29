package app.nuvio.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    val COMPATIBILITY_NUVIO = Compatibility(
        name = "Nuvio",
        packageName = "com.nuvio.app",
        apkFileType = ApkFileType.APK,
        appIconColor = 0x101820,
        targets = listOf(
            AppTarget(
                version = "1.1.0-beta.12",
            ),
            AppTarget(
                version = null,
                isExperimental = true,
            ),
        ),
    )
}

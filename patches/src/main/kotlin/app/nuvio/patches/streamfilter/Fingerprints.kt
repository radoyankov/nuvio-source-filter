package app.nuvio.patches.streamfilter

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.methodCall
import app.morphe.patcher.string

internal object StreamItemToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
    filters = listOf(
        string("StreamItem(name="),
    ),
)

internal object StreamBehaviorHintsToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
    filters = listOf(
        string("StreamBehaviorHints(bingeGroup="),
    ),
)

internal object StreamDebridCacheStatusToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
    filters = listOf(
        string("StreamDebridCacheStatus(providerId="),
    ),
)

internal object AddonStreamGroupToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
    filters = listOf(
        string("AddonStreamGroup(addonName="),
    ),
)

internal object StreamsUiStateToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
    filters = listOf(
        string("StreamsUiState(requestToken="),
    ),
)

internal object StreamsRepositoryLoadFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        string("Skipping stream reload for unchanged request type="),
    ),
)

internal object StreamsScreenStreamListFingerprint : Fingerprint(
    definingClass = "Lcom/nuvio/app/features/streams/StreamsScreenKt;",
    name = "StreamList",
    returnType = "V",
)

internal object MainActivityOnCreateFingerprint : Fingerprint(
    definingClass = "Lcom/nuvio/app/MainActivity;",
    name = "onCreate",
    returnType = "V",
    parameters = listOf("Landroid/os/Bundle;"),
    filters = listOf(
        methodCall(name = "onCreate"),
    ),
)

internal object MainActivityOnDestroyFingerprint : Fingerprint(
    definingClass = "Lcom/nuvio/app/MainActivity;",
    name = "onDestroy",
    returnType = "V",
    parameters = emptyList(),
)

internal object StreamRouteToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
    filters = listOf(
        string("StreamRoute(launchId="),
    ),
)

internal object PlayerRouteToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
    filters = listOf(
        string("PlayerRoute(launchId="),
    ),
)

internal object PartyRouteToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
    filters = listOf(
        string("PartyRoute(code="),
    ),
)

internal object StreamSourceChipFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(string("filter_chip_scale")),
)

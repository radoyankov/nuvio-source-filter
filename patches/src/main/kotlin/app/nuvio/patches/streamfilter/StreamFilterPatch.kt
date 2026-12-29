package app.nuvio.patches.streamfilter

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefBy
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.addPatchInterface
import app.nuvio.patches.shared.Constants.COMPATIBILITY_NUVIO
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

private const val EXT_HELPER = "Lapp/nuvio/extension/StreamFilterHelper;"
private const val EXT_COMPOSE = "Lapp/nuvio/extension/StreamFilterCompose;"
private const val EXT_OVERLAY = "Lapp/nuvio/extension/StreamFilterOverlay;"
private const val ITEM_BRIDGE = "Lapp/nuvio/extension/StreamItemBridge;"
private const val GROUP_BRIDGE = "Lapp/nuvio/extension/StreamGroupBridge;"
private const val REPO_BRIDGE = "Lapp/nuvio/extension/StreamRepoBridge;"

private fun Method.igetFields(): List<FieldReference> =
    implementation?.instructions
        ?.filter { it.opcode in IGET_OPCODES }
        ?.mapNotNull { (it as? ReferenceInstruction)?.reference as? FieldReference }
        .orEmpty()

private val IGET_OPCODES = setOf(
    Opcode.IGET,
    Opcode.IGET_WIDE,
    Opcode.IGET_OBJECT,
    Opcode.IGET_BOOLEAN,
    Opcode.IGET_BYTE,
    Opcode.IGET_CHAR,
    Opcode.IGET_SHORT,
)

private fun FieldReference.format(): String = "$definingClass->$name:$type"

private fun ClassDef.findSingleInstanceFieldOfType(type: String, label: String): FieldReference =
    instanceFields.singleOrNull { it.type == type }
        ?: throw PatchException("Could not find unique $label field ($type) on ${this.type}")

@Suppress("unused")
val streamFilterPatch = patch(
    name = "Stream filter",
    description = "Adds on-the-fly resolution, max file size, HDR/SDR, and keyword filtering to the stream selection screen.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_NUVIO)

    extendWith("extensions/extension.mpe")

    execute {
        // 1. Resolve obfuscated data class structures from their Kotlin data-class toString() methods.
        val hintsType = StreamBehaviorHintsToStringFingerprint.classDef.type
        val hintsFields = StreamBehaviorHintsToStringFingerprint.originalMethod.igetFields()
        val videoSizeField = hintsFields.singleOrNull { it.type == "Ljava/lang/Long;" }
            ?: throw PatchException("Could not locate StreamBehaviorHints.videoSize field.")
        val hintsStrings = hintsFields.filter { it.type == "Ljava/lang/String;" }
        val filenameField = hintsStrings.getOrNull(2)
            ?: throw PatchException("Could not locate StreamBehaviorHints.filename field.")

        val cacheStatusType = StreamDebridCacheStatusToStringFingerprint.classDef.type
        val cacheFields = StreamDebridCacheStatusToStringFingerprint.originalMethod.igetFields()
        val cachedSizeField = cacheFields.singleOrNull { it.type == "Ljava/lang/Long;" }
            ?: throw PatchException("Could not locate StreamDebridCacheStatus.cachedSize field.")
        val cacheStateField = cacheFields.singleOrNull { field ->
            field.type.startsWith("L") &&
                field.type != "Ljava/lang/String;" &&
                field.type != "Ljava/lang/Long;" &&
                classDefBy(field.type).superclass == "Ljava/lang/Enum;"
        } ?: throw PatchException("Could not locate StreamDebridCacheStatus.state enum field.")

        val streamItemClass = StreamItemToStringFingerprint.classDef
        val itemFields = StreamItemToStringFingerprint.originalMethod.igetFields()
        val itemStrings = itemFields.filter { it.type == "Ljava/lang/String;" }
        val itemNameField = itemStrings.getOrNull(0)
            ?: throw PatchException("Could not locate StreamItem.name field.")
        val itemTitleField = itemStrings.getOrNull(1)
            ?: throw PatchException("Could not locate StreamItem.title field.")
        val itemDescField = itemStrings.getOrNull(2)
            ?: throw PatchException("Could not locate StreamItem.description field.")
        val itemHintsField = streamItemClass.findSingleInstanceFieldOfType(hintsType, "behaviorHints")
        val itemCacheField = streamItemClass.findSingleInstanceFieldOfType(cacheStatusType, "debridCacheStatus")

        // 2. Implement StreamItemBridge on StreamItem (zero runtime reflection).
        val streamItemMutable = mutableClassDefBy(streamItemClass)
        streamItemMutable.addPatchInterface(
            ITEM_BRIDGE,
            "patch_getSearchText",
            """
                new-instance v0, Ljava/lang/StringBuilder;
                invoke-direct { v0 }, Ljava/lang/StringBuilder;-><init>()V

                iget-object v1, p0, ${itemNameField.format()}
                if-eqz v1, :skip_name
                invoke-virtual { v0, v1 }, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const/16 v1, 0x20
                invoke-virtual { v0, v1 }, Ljava/lang/StringBuilder;->append(C)Ljava/lang/StringBuilder;
                :skip_name

                iget-object v1, p0, ${itemTitleField.format()}
                if-eqz v1, :skip_title
                invoke-virtual { v0, v1 }, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const/16 v1, 0x20
                invoke-virtual { v0, v1 }, Ljava/lang/StringBuilder;->append(C)Ljava/lang/StringBuilder;
                :skip_title

                iget-object v1, p0, ${itemDescField.format()}
                if-eqz v1, :skip_desc
                invoke-virtual { v0, v1 }, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const/16 v1, 0x20
                invoke-virtual { v0, v1 }, Ljava/lang/StringBuilder;->append(C)Ljava/lang/StringBuilder;
                :skip_desc

                iget-object v1, p0, ${itemHintsField.format()}
                if-eqz v1, :skip_hints
                iget-object v1, v1, ${filenameField.format()}
                if-eqz v1, :skip_hints
                invoke-virtual { v0, v1 }, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                :skip_hints

                invoke-virtual { v0 }, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
                move-result-object v0
                return-object v0
            """.trimIndent(),
        )
        streamItemMutable.addPatchInterface(
            ITEM_BRIDGE,
            "patch_getSizeBytes",
            """
                iget-object v0, p0, ${itemCacheField.format()}
                if-eqz v0, :check_hints
                iget-object v0, v0, ${cachedSizeField.format()}
                if-eqz v0, :check_hints
                invoke-virtual { v0 }, Ljava/lang/Long;->longValue()J
                move-result-wide v0
                const-wide/16 v2, 0x0
                cmp-long v4, v0, v2
                if-lez v4, :check_hints
                return-wide v0

                :check_hints
                iget-object v0, p0, ${itemHintsField.format()}
                if-eqz v0, :unknown
                iget-object v0, v0, ${videoSizeField.format()}
                if-eqz v0, :unknown
                invoke-virtual { v0 }, Ljava/lang/Long;->longValue()J
                move-result-wide v0
                const-wide/16 v2, 0x0
                cmp-long v4, v0, v2
                if-lez v4, :unknown
                return-wide v0

                :unknown
                const-wide/16 v0, -0x1
                return-wide v0
            """.trimIndent(),
        )
        streamItemMutable.addPatchInterface(
            ITEM_BRIDGE,
            "patch_isCachedDebrid",
            """
                iget-object v0, p0, ${itemCacheField.format()}
                if-nez v0, :check_state
                const/4 v0, 0x0
                return v0

                :check_state
                iget-object v0, v0, ${cacheStateField.format()}
                if-nez v0, :check_name
                const/4 v0, 0x0
                return v0

                :check_name
                invoke-virtual { v0 }, Ljava/lang/Enum;->name()Ljava/lang/String;
                move-result-object v0
                const-string v1, "CACHED"
                invoke-virtual { v1, v0 }, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v0
                return v0
            """.trimIndent(),
        )

        // 3. Implement StreamGroupBridge on AddonStreamGroup.
        val groupClass = AddonStreamGroupToStringFingerprint.classDef
        val groupFields = AddonStreamGroupToStringFingerprint.originalMethod.igetFields()
        val groupStrings = groupFields.filter { it.type == "Ljava/lang/String;" }
        val groupAddonNameField = groupStrings.getOrNull(0)
            ?: throw PatchException("Could not locate AddonStreamGroup.addonName field.")
        val groupAddonIdField = groupStrings.getOrNull(1)
            ?: throw PatchException("Could not locate AddonStreamGroup.addonId field.")
        val groupStreamsField = groupFields.singleOrNull { it.type == "Ljava/util/List;" }
            ?: throw PatchException("Could not locate AddonStreamGroup.streams field.")
        val groupLoadingField = groupFields.singleOrNull { it.type == "Z" }
            ?: throw PatchException("Could not locate AddonStreamGroup.isLoading field.")
        val groupErrorField = groupStrings.getOrNull(2)
            ?: throw PatchException("Could not locate AddonStreamGroup.error field.")
        val groupDisplayNameField = groupStrings.getOrNull(3)
            ?: throw PatchException("Could not locate AddonStreamGroup.displayName field.")
        val groupCtor = groupClass.methods.singleOrNull { method ->
            method.name == "<init>" && method.parameterTypes == listOf(
                "Ljava/lang/String;",
                "Ljava/lang/String;",
                "Ljava/util/List;",
                "Z",
                "Ljava/lang/String;",
                "Ljava/lang/String;",
            )
        } ?: throw PatchException("Could not locate 6-arg AddonStreamGroup constructor.")

        val groupMutable = mutableClassDefBy(groupClass)
        groupMutable.addPatchInterface(GROUP_BRIDGE, "patch_getStreams", groupStreamsField)
        groupMutable.addPatchInterface(
            GROUP_BRIDGE,
            "patch_withStreams",
            """
                new-instance v0, ${groupClass.type}
                iget-object v1, p0, ${groupAddonNameField.format()}
                iget-object v2, p0, ${groupAddonIdField.format()}
                move-object v3, p1
                iget-boolean v4, p0, ${groupLoadingField.format()}
                iget-object v5, p0, ${groupErrorField.format()}
                iget-object v6, p0, ${groupDisplayNameField.format()}
                invoke-direct/range { v0 .. v6 }, ${groupClass.type}-><init>(Ljava/lang/String;Ljava/lang/String;Ljava/util/List;ZLjava/lang/String;Ljava/lang/String;)V
                return-object v0
            """.trimIndent(),
        )

        // 4. Filter StreamsUiState.filteredGroups() on every return path.
        val uiStateClass = StreamsUiStateToStringFingerprint.classDef
        val uiStateFields = StreamsUiStateToStringFingerprint.originalMethod.igetFields()
        val uiStateStrings = uiStateFields.filter { it.type == "Ljava/lang/String;" }
        val uiStateBooleans = uiStateFields.filter { it.type == "Z" }
        val uiStateGroupsField = uiStateFields.firstOrNull { it.type == "Ljava/util/List;" }
            ?: throw PatchException("Could not locate StreamsUiState.groups field.")
        val uiStateSelectedFilterField = uiStateStrings.getOrNull(1)
            ?: throw PatchException("Could not locate StreamsUiState.selectedFilter field.")
        val uiStateOverlayVisibleField = uiStateBooleans.getOrNull(3)
            ?: throw PatchException("Could not locate StreamsUiState.showDirectAutoPlayOverlay field.")
        val uiStateOverlayMsgField = uiStateStrings.getOrNull(2)
            ?: throw PatchException("Could not locate StreamsUiState.overlayMessage field.")

        val uiStateMutable = mutableClassDefBy(uiStateClass)
        val filteredGroupsMethod = uiStateMutable.methods.singleOrNull { method ->
            method.parameterTypes.isEmpty() &&
                method.returnType == "Ljava/util/List;" &&
                method.igetFields().any { it.name == uiStateGroupsField.name } &&
                method.igetFields().any { it.name == uiStateSelectedFilterField.name }
        } ?: throw PatchException("Could not locate StreamsUiState.filteredGroups() method.")

        val returnIndices = filteredGroupsMethod.implementation!!.instructions
            .withIndex()
            .filter { it.value.opcode == Opcode.RETURN_OBJECT }
            .map { it.index }
            .asReversed()
        if (returnIndices.isEmpty()) {
            throw PatchException("StreamsUiState.filteredGroups() has no RETURN_OBJECT instructions.")
        }
        for (idx in returnIndices) {
            val reg = (filteredGroupsMethod.implementation!!.instructions[idx] as OneRegisterInstruction).registerA
            filteredGroupsMethod.addInstructions(
                idx,
                """
                    invoke-static/range { v$reg .. v$reg }, $EXT_HELPER->filterGroups(Ljava/util/List;)Ljava/util/List;
                    move-result-object v$reg
                """.trimIndent(),
            )
        }

        // 5. Wire StreamsRepository bridge for instant UI refresh and cleanup on clear/cancel.
        val repoClass = StreamsRepositoryLoadFingerprint.classDef
        val repoMutable = mutableClassDefBy(repoClass)
        val repoInstanceField = repoClass.staticFields.singleOrNull { it.type == repoClass.type }
            ?: throw PatchException("Could not locate StreamsRepository.INSTANCE field.")
        val setOverlayMethod = repoMutable.methods.singleOrNull { method ->
            AccessFlags.STATIC.isSet(method.accessFlags) &&
                method.returnType == "V" &&
                method.parameterTypes == listOf("Ljava/lang/String;", "Z")
        } ?: throw PatchException("Could not locate StreamsRepository.setOverlayVisible(String, boolean).")

        val uiStateFlowField = setOverlayMethod.implementation!!.instructions
            .filter { it.opcode == Opcode.SGET_OBJECT }
            .mapNotNull { (it as? ReferenceInstruction)?.reference as? FieldReference }
            .firstOrNull { it.definingClass == repoClass.type }
            ?: throw PatchException("Could not locate StreamsRepository._uiState MutableStateFlow field.")

        val getValueInsn = setOverlayMethod.implementation!!.instructions.firstOrNull { insn ->
            (insn.opcode == Opcode.INVOKE_VIRTUAL || insn.opcode == Opcode.INVOKE_INTERFACE) &&
                ((insn as? ReferenceInstruction)?.reference as? MethodReference)?.let { ref ->
                    ref.name == "getValue" && ref.parameterTypes.isEmpty()
                } == true
        } ?: throw PatchException("Could not locate StateFlow.getValue() call in StreamsRepository.setOverlayVisible.")
        val getValueRef = (getValueInsn as ReferenceInstruction).reference as MethodReference
        val getValueOp = if (getValueInsn.opcode == Opcode.INVOKE_INTERFACE) "invoke-interface" else "invoke-virtual"

        repoMutable.addPatchInterface(
            REPO_BRIDGE,
            "patch_refreshStreams",
            """
                sget-object v0, ${uiStateFlowField.format()}
                $getValueOp { v0 }, ${getValueRef.definingClass}->${getValueRef.name}()${getValueRef.returnType}
                move-result-object v0
                check-cast v0, ${uiStateClass.type}
                iget-boolean v1, v0, ${uiStateOverlayVisibleField.format()}
                if-eqz v1, :refresh
                return-void

                :refresh
                iget-object v1, v0, ${uiStateOverlayMsgField.format()}
                if-nez v1, :set_null
                const-string v1, ""
                goto :emit

                :set_null
                const/4 v1, 0x0

                :emit
                const/4 v2, 0x0
                invoke-static { v1, v2 }, ${setOverlayMethod.definingClass}->${setOverlayMethod.name}(Ljava/lang/String;Z)V
                return-void
            """.trimIndent(),
        )

        val clinit = repoMutable.methods.singleOrNull { it.name == "<clinit>" }
            ?: throw PatchException("Could not locate StreamsRepository.<clinit>.")
        val clinitRetIndex = clinit.implementation!!.instructions.indexOfLast { it.opcode == Opcode.RETURN_VOID }
        if (clinitRetIndex < 0) {
            throw PatchException("StreamsRepository.<clinit> has no RETURN_VOID instruction.")
        }
        clinit.addInstructions(
            clinitRetIndex,
            """
                sget-object t0, ${repoInstanceField.format()}
                invoke-static { t0 }, $EXT_HELPER->setRepository(Ljava/lang/Object;)V
            """.trimIndent(),
        )

        // Add an icon chip immediately before the refresh chip inside the
        // existing horizontally scrolling Compose row.
        val chipClass = mutableClassDefBy(StreamSourceChipFingerprint.classDef)
        val chip = chipClass.methods.single { method ->
            method.name == StreamSourceChipFingerprint.originalMethod.name &&
                method.parameterTypes == StreamSourceChipFingerprint.originalMethod.parameterTypes
        }
        // Read the active Material color scheme from the source chip composition.
        // Both selected and unselected branches obtain the same scheme.
        val schemeCasts = chip.implementation!!.instructions.withIndex().filter { (_, insn) ->
            insn.opcode == Opcode.CHECK_CAST &&
                ((insn as? ReferenceInstruction)?.reference as? TypeReference)?.type == "Los5;"
        }.map { (index, insn) -> index to (insn as OneRegisterInstruction).registerA }
        if (schemeCasts.isEmpty()) throw PatchException("Could not locate the Nuvio color scheme.")
        for ((index, register) in schemeCasts.asReversed()) {
            chip.addInstructions(
                index + 1,
                """
                    invoke-static/range { v$register .. v$register }, $EXT_COMPOSE->captureTheme(Ljava/lang/Object;)V
                """.trimIndent(),
            )
        }
        val iconType = chip.parameterTypes[1].toString()
        val refresh = chipClass.methods.singleOrNull { method ->
            method.returnType == "V" && method.parameterTypes.size == 4 &&
                method.parameterTypes[0] == "Z" &&
                method.implementation?.instructions?.any { insn ->
                    val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
                    ref?.definingClass == chip.definingClass && ref.name == chip.name &&
                        ref.parameterTypes == chip.parameterTypes
                } == true
        } ?: throw PatchException("Could not locate the source refresh chip.")
        val actionType = refresh.parameterTypes[1].toString()
        val iconCall = refresh.implementation!!.instructions.indexOfFirst { insn ->
            val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
            insn.opcode == Opcode.INVOKE_STATIC && ref?.returnType == iconType
        }
        if (iconCall < 0 || refresh.implementation!!.instructions[iconCall + 1].opcode != Opcode.MOVE_RESULT_OBJECT) {
            throw PatchException("Could not locate the refresh icon.")
        }
        val iconRegister = (refresh.implementation!!.instructions[iconCall + 1] as OneRegisterInstruction).registerA
        val descriptionCall = refresh.implementation!!.instructions.indexOfFirst { insn ->
            val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
            insn.opcode == Opcode.INVOKE_STATIC && ref?.returnType == "Ljava/lang/String;"
        }
        if (descriptionCall <= iconCall ||
            refresh.implementation!!.instructions[descriptionCall + 1].opcode != Opcode.MOVE_RESULT_OBJECT
        ) {
            throw PatchException("Could not locate the refresh accessibility description.")
        }
        val descriptionRegister = (refresh.implementation!!.instructions[descriptionCall + 1] as OneRegisterInstruction).registerA
        refresh.addInstructions(
            descriptionCall + 2,
            """
                invoke-static { p1, v$descriptionRegister }, $EXT_COMPOSE->filterDescription(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/String;
                move-result-object v$descriptionRegister
            """.trimIndent(),
        )
        refresh.addInstructions(
            iconCall + 2,
            """
                invoke-static { p1, v$iconRegister }, $EXT_COMPOSE->filterIcon(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v$iconRegister
                check-cast v$iconRegister, $iconType
            """.trimIndent(),
        )
        // Reuse the refresh composable for a separate, icon-only chip. Its
        // callback identifies the filter instance and opens the filter dialog.
        refresh.addInstructions(
            0,
            """
                move-object/from16 v0, p1
                invoke-static { v0 }, $EXT_COMPOSE->isFilterAction(Ljava/lang/Object;)Z
                move-result v0
                if-nez v0, :render_refresh
                const-class v1, $actionType
                invoke-static { v1 }, $EXT_COMPOSE->getFilterAction(Ljava/lang/Class;)Ljava/lang/Object;
                move-result-object v1
                check-cast v1, $actionType
                move-object/from16 v2, p2
                const/4 v0, 0x0
                const/4 v3, 0x0
                invoke-static { v0, v1, v2, v3 }, ${refresh.definingClass}->${refresh.name}(Z${actionType}${refresh.parameterTypes[2]}I)V
                :render_refresh
            """.trimIndent(),
        )

        // 7. Attach/detach the overlay on MainActivity lifecycle.
        val onCreate = MainActivityOnCreateFingerprint.method
        val superOnCreateIdx = MainActivityOnCreateFingerprint.instructionMatches.first().index
        onCreate.addInstructions(
            superOnCreateIdx + 1,
            """
                invoke-static { p0 }, $EXT_OVERLAY->attach(Landroid/app/Activity;)V
            """.trimIndent(),
        )
        MainActivityOnDestroyFingerprint.method.addInstructions(
            0,
            """
                invoke-static { p0 }, $EXT_OVERLAY->detach(Landroid/app/Activity;)V
            """.trimIndent(),
        )

    }
}

package app.morphe.patches.instagram.direct.plusmenu

import app.morphe.patcher.patch.mutableClassDefBy as globalMutableClassDefBy
import app.morphe.patcher.patch.classDefBy as globalClassDefBy

import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patches.instagram.misc.extension.classesHolding
import app.morphe.patches.instagram.misc.extension.classesAccessing
import app.morphe.patches.instagram.misc.extension.localRegisterCount
import app.morphe.util.RegisterLiveness
import app.morphe.util.addInstructionsAtControlFlowLabel
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

internal data class EmptyPlusBranch(val at: Int, val receiver: Int, val scratch: Int)

internal data class EmptyPlusSite(val owner: String, val method: String, val parameters: List<String>,
    val branches: List<EmptyPlusBranch>, val field: String)

/** Discover MORE's native item and the field receiving its constructor's overflow list. */
@Suppress("DEPRECATION") // Legacy shared-helper boundary; lookups use the global API.
internal fun BytecodePatchContext.findEmptyPlusMenu(): EmptyPlusSite {
    fun refuse(why: String): Nothing = throw PatchException("Chat plus menu: $why")
    val holding = classesHolding(*PLUS_BUTTON_NAMES.toTypedArray())
    val enums = holding.filter { it.superclass == "Ljava/lang/Enum;" }
    // Instagram 459 dropped MORE from the composer enum; PLUS carries the overflow list there.
    val moreName = if (enums.any { "MORE" in constantFields(it) }) "MORE" else "PLUS"
    val enum = enums.singleOrNull { moreName in constantFields(it) } ?: refuse("no unique composer $moreName enum")
    val more = constantFields(enum).getValue(moreName)
    val items = classesAccessing(enum.type, more, Opcode.SGET_OBJECT).filter { candidate ->
        candidate.methods.any { method -> method.name == "<init>" &&
            method.parameterTypes.count { it.toString() == "Ljava/util/List;" } == 1 }
    }
    val item = items.singleOrNull() ?: refuse("${items.size} MORE item classes")
    val ctor = item.methods.single { it.name == "<init>" && it.parameterTypes.any { p -> p.toString() == "Ljava/util/List;" } }
    val impl = ctor.implementation ?: refuse("no MORE constructor code")
    val parameters = ctor.parameterTypes.map(Any::toString)
    val first = impl.registerCount - 1 - parameters.sumOf { if (it == "J" || it == "D") 2 else 1 }
    val listParameter = first + 1 + parameters.take(parameters.indexOf("Ljava/util/List;")).sumOf { if (it == "J" || it == "D") 2 else 1 }
    val aliases = mutableSetOf(listParameter)
    val fields = mutableListOf<FieldReference>()
    for (ins in impl.instructions) {
        val ref = (ins as? ReferenceInstruction)?.reference
        if (ins.opcode == Opcode.IPUT_OBJECT && ref is FieldReference && ref.type == "Ljava/util/List;" &&
            (ins as TwoRegisterInstruction).registerA in aliases) fields += ref
        if (ins is TwoRegisterInstruction && ins.opcode in setOf(Opcode.MOVE_OBJECT, Opcode.MOVE_OBJECT_FROM16, Opcode.MOVE_OBJECT_16)) {
            if (ins.registerB in aliases) aliases += ins.registerA else aliases -= ins.registerA
        } else if (ins.opcode.setsRegister() && ins is OneRegisterInstruction) aliases -= ins.registerA
    }
    val field = fields.singleOrNull() ?: refuse("no unique MORE overflow field")
    val base = globalClassDefBy(item.superclass ?: refuse("MORE item has no base"))
    val methods = base.methods.filter { it.returnType == "Z" && it.parameterTypes.size == 5 &&
        it.parameterTypes.takeLast(3).all { p -> p.toString() == "Z" } }
    val found = methods.flatMap { method ->
        val code = method.implementation?.instructions?.toList().orEmpty()
        code.indices.filter { i -> code[i].opcode == Opcode.CHECK_CAST &&
            ((code[i] as? ReferenceInstruction)?.reference as? TypeReference)?.type == item.type }.map { at ->
            val receiver = (code[at] as OneRegisterInstruction).registerA
            val scratch = (0 until minOf(16, method.localRegisterCount())).firstOrNull { it != receiver && it !in RegisterLiveness.of(method).liveInto(at + 1) }
                ?: refuse("no spare register in MORE availability")
            if (receiver > 15) refuse("MORE receiver exceeds iget register range")
            Pair(method, EmptyPlusBranch(at + 1, receiver, scratch))
        }
    }
    val method = found.map { it.first }.distinct().singleOrNull()
        ?: refuse("${found.size} MORE availability branches across ${found.map { it.first }.distinct().size} methods")
    if (found.isEmpty()) refuse("no MORE availability branches")
    val fieldRef = "${field.definingClass}->${field.name}:${field.type}"
    return EmptyPlusSite(base.type, method.name, method.parameterTypes.map(Any::toString),
        found.map { it.second }, fieldRef)
}

@Suppress("DEPRECATION") // Legacy shared-helper boundary; lookups use the global API.
internal fun BytecodePatchContext.hideEmptyPlusMenu(site: EmptyPlusSite) {
    val method = globalMutableClassDefBy(site.owner).methods.single { it.name == site.method &&
        it.parameterTypes.map(Any::toString) == site.parameters }
    for (branch in site.branches.sortedByDescending { it.at }) {
        method.addInstructionsAtControlFlowLabel(branch.at, """
            iget-object v${branch.scratch}, v${branch.receiver}, ${site.field}
            invoke-static {v${branch.scratch}}, $PLUS_MENU->empty(Ljava/util/List;)Z
            move-result v${branch.scratch}
            if-eqz v${branch.scratch}, :native_more
            const/4 v${branch.scratch}, 0x0
            return v${branch.scratch}
            :native_more
            nop
        """)
    }
}

@Suppress("DEPRECATION") // Legacy shared-helper boundary; lookups use the global API.
internal fun BytecodePatchContext.removeEmptyComposerItem(builder: PlusMenuSite, site: EmptyPlusSite) {
    val type = site.field.substringBefore("->")
    val item = globalMutableClassDefBy(type)
    item.accessFlags = item.accessFlags or AccessFlags.PUBLIC.value
    item.fields.single { "$type->${it.name}:${it.type}" == site.field }.apply {
        accessFlags = (accessFlags and (AccessFlags.PRIVATE.value or AccessFlags.PROTECTED.value).inv()) or AccessFlags.PUBLIC.value
    }
    globalMutableClassDefBy(PLUS_MENU).methods.single { it.name == "emptyMore" }.addInstructions(0, """
        instance-of p1, p0, $type
        if-eqz p1, :not_more
        check-cast p0, $type
        iget-object p0, p0, ${site.field}
        invoke-static {p0}, $PLUS_MENU->empty(Ljava/util/List;)Z
        move-result p1
        return p1
        :not_more
        const/4 p1, 0x0
        return p1
    """)
    val method = globalMutableClassDefBy(builder.type).methods.single {
        it.name == builder.name && it.parameterTypes.map(Any::toString) == builder.parameters
    }
    val code = method.implementation!!.instructions.toList()
    code.indices.filter { code[it].opcode == Opcode.RETURN_OBJECT }.asReversed().forEach { at ->
        val register = (code[at] as OneRegisterInstruction).registerA
        method.addInstructionsAtControlFlowLabel(at, """
            invoke-static/range {v$register .. v$register}, $PLUS_MENU->composer(Ljava/util/List;)Ljava/util/List;
            move-result-object v$register
        """)
    }
}

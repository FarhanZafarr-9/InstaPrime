package app.morphe.patches.instagram.direct.plusmenu

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefBy as globalClassDefBy
import app.morphe.patcher.patch.mutableClassDefBy as globalMutableClassDefBy
import app.morphe.patches.instagram.misc.extension.freeLocalsAt
import app.morphe.patches.instagram.misc.extension.parameterRegisterNumber
import app.morphe.util.addInstructionsAtControlFlowLabel
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Field
import com.android.tools.smali.dexlib2.iface.Method

private const val PATCH = "Chat plus menu"
private const val ALPHA_VIEW = "Lcom/instagram/common/ui/colorfilter/ColorFilterAlphaImageView;"
private const val BUTTON_FOR = "$PLUS_MENU->buttonFor(Ljava/lang/Object;)Landroid/view/View;"
private const val BIND_HOST = "$PLUS_MENU->bindHost(Ljava/lang/Object;Landroid/view/View;)V"

/** How the extension reaches the native plus icon from the composer's button-list builder. */
internal sealed class PlusButtonPlan {
    /** Older builds: builder -> composer controller -> plus controller -> icon. */
    data class Direct(val fields: List<Field>) : PlusButtonPlan()

    /**
     * 459 split the composer state builder from its view controller: the builder and the plus
     * controller share a host object, so the plus constructor registers its icon under that host.
     */
    data class Keyed(
        val builderKey: Field,
        val hostKey: Field,
        val view: Field,
        val registration: Method,
    ) : PlusButtonPlan()
}

/** Identify the native plus view by constructor shapes, never by obfuscated field names. */
@Suppress("DEPRECATION") // Legacy shared-helper boundary; lookups use the global API.
internal fun BytecodePatchContext.plusButtonPlan(builder: PlusMenuSite): PlusButtonPlan {
    fun refuse(why: String = "no unique native plus view field chain"): Nothing =
        throw PatchException("$PATCH: $why")
    fun type(field: Field): ClassDef? = runCatching { globalClassDefBy(field.type) }.getOrNull()
    fun oldController(types: List<String>) = types.take(4) == listOf(
        "Landroid/app/Activity;", "Landroid/view/View;", "Landroid/widget/FrameLayout;",
        "Lcom/instagram/common/session/UserSession;",
    )
    fun oldPlus(types: List<String>) = types.size == 7 &&
        types.take(2) == listOf("Landroid/app/Activity;", "Landroid/view/View;") &&
        types.takeLast(3) == listOf("Lkotlin/jvm/functions/Function0;", "Z", "Z")
    fun ClassDef.hasConstructor(test: (List<String>) -> Boolean) = methods.any {
        it.name == "<init>" && test(it.parameterTypes.map(Any::toString))
    }

    val builderClass = globalClassDefBy(builder.type)
    val controllers = builderClass.fields.filter { field ->
        type(field)?.hasConstructor(::oldController) == true
    }
    if (controllers.size > 1) refuse("${controllers.size} native plus controllers on ${builder.type}")
    if (controllers.size == 1) {
        val controller = controllers.single()
        val plus = type(controller)!!.fields.singleOrNull { field ->
            type(field)?.hasConstructor(::oldPlus) == true
        } ?: refuse("no native plus controller inside ${controller.type}")
        val view = type(plus)!!.fields.singleOrNull { it.type == ALPHA_VIEW }
            ?: refuse("no native plus icon inside ${plus.type}")
        val fields = listOf(controller, plus, view)
        if (fields.any { AccessFlags.STATIC.isSet(it.accessFlags) }) refuse()
        return PlusButtonPlan.Direct(fields)
    }

    // 459: locate the plus controller by its unique constructor shape and common host field.
    val allClasses = mutableListOf<ClassDef>()
    classDefForEach { allClasses += it }
    val plusClasses = allClasses.filter { candidate ->
        candidate.fields.any { it.type == ALPHA_VIEW } &&
            candidate.methods.any { it.name == "<init>" && oldPlus(it.parameterTypes.map(Any::toString)) }
    }
    val plusClass = plusClasses.singleOrNull() ?: refuse("${plusClasses.size} native plus controllers")
    val registration = plusClass.methods.singleOrNull {
        it.name == "<init>" && oldPlus(it.parameterTypes.map(Any::toString))
    } ?: refuse("${plusClass.type} has no single native plus constructor")
    val view = plusClass.fields.singleOrNull { it.type == ALPHA_VIEW }
        ?: refuse("${plusClass.type} has no single native plus icon")
    val builderUnique = builderClass.fields.filter {
        it.type.startsWith("L") && !AccessFlags.STATIC.isSet(it.accessFlags)
    }.groupBy { it.type }.filterValues { it.size == 1 }
    val shared = builderUnique.mapNotNull { (fieldType, builderFields) ->
        val plusFields = plusClass.fields.filter {
            it.type == fieldType && !AccessFlags.STATIC.isSet(it.accessFlags)
        }
        if (plusFields.size == 1) builderFields.single() to plusFields.single() else null
    }
    val host = shared.singleOrNull() ?: refuse(
        "${shared.size} native plus host fields shared between ${builder.type} and ${plusClass.type}",
    )
    if (AccessFlags.STATIC.isSet(view.accessFlags)) refuse("native plus icon is static")
    return PlusButtonPlan.Keyed(host.first, host.second, view, registration)
}

private fun Field.ref(): String = "$definingClass->$name:$type"

private fun widen(ownerName: String, field: Field) {
    val owner = globalMutableClassDefBy(ownerName)
    owner.accessFlags = (owner.accessFlags and (AccessFlags.PRIVATE.value or AccessFlags.PROTECTED.value).inv()) or AccessFlags.PUBLIC.value
    owner.fields.single { it.name == field.name }.apply {
        accessFlags = (accessFlags and (AccessFlags.PRIVATE.value or AccessFlags.PROTECTED.value).inv()) or AccessFlags.PUBLIC.value
    }
}

@Suppress("DEPRECATION") // Legacy shared-helper boundary; lookups use the global API.
internal fun BytecodePatchContext.readPlusButton(plan: PlusButtonPlan) {
    when (plan) {
        is PlusButtonPlan.Direct -> {
            for (field in plan.fields) widen(field.definingClass, field)
            val reads = plan.fields.joinToString("\n") {
                "iget-object p0, p0, ${it.ref()}\nif-eqz p0, :no_button"
            }
            globalMutableClassDefBy(PLUS_MENU).methods.single { it.name == "button" }.addInstructions(0, """
                check-cast p0, ${plan.fields.first().definingClass}
                $reads
                return-object p0
                :no_button
                const/4 p0, 0x0
                return-object p0
            """)
        }
        is PlusButtonPlan.Keyed -> {
            widen(plan.builderKey.definingClass, plan.builderKey)
            globalMutableClassDefBy(PLUS_MENU).methods.single { it.name == "button" }.addInstructions(0, """
                check-cast p0, ${plan.builderKey.definingClass}
                iget-object p0, p0, ${plan.builderKey.ref()}
                invoke-static {p0}, $BUTTON_FOR
                move-result-object p0
                return-object p0
            """)
            val parameters = plan.registration.parameterTypes.map(Any::toString)
            val constructor = globalMutableClassDefBy(plan.registration.definingClass).methods.single {
                it.name == "<init>" && it.parameterTypes.map(Any::toString) == parameters
            }
            val code = constructor.implementation?.instructions?.toList().orEmpty()
            val returns = code.indices.filter { code[it].opcode == Opcode.RETURN_VOID }
            if (returns.isEmpty()) throw PatchException("$PATCH: ${plan.registration.definingClass} constructor has no return")
            val receiver = constructor.parameterRegisterNumber(0)
            for (at in returns.asReversed()) {
                if (receiver <= 15) {
                    val locals = constructor.freeLocalsAt("$PATCH (native plus host)", at, 2)
                    constructor.addInstructionsAtControlFlowLabel(at, """
                        iget-object v${locals[0]}, p0, ${plan.hostKey.ref()}
                        iget-object v${locals[1]}, p0, ${plan.view.ref()}
                        invoke-static {v${locals[0]}, v${locals[1]}}, $BIND_HOST
                    """)
                } else {
                    val locals = constructor.freeLocalsAt("$PATCH (native plus host)", at, 3)
                    constructor.addInstructionsAtControlFlowLabel(at, """
                        move-object/from16 v${locals[0]}, p0
                        iget-object v${locals[1]}, v${locals[0]}, ${plan.hostKey.ref()}
                        iget-object v${locals[2]}, v${locals[0]}, ${plan.view.ref()}
                        invoke-static {v${locals[1]}, v${locals[2]}}, $BIND_HOST
                    """)
                }
            }
        }
    }
}

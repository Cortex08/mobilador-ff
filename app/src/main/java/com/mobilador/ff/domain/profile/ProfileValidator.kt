package com.mobilador.ff.domain.profile

import com.mobilador.ff.domain.model.ControlMapping
import com.mobilador.ff.domain.model.ControlType
import com.mobilador.ff.domain.model.InputSource
import com.mobilador.ff.domain.model.MappingProfile
import kotlin.math.hypot

enum class IssueSeverity { ERROR, WARNING }

enum class IssueCode {
    EMPTY_NAME,
    NAME_TOO_LONG,
    TOO_MANY_CONTROLS,
    DUPLICATE_CONTROL_ID,
    EMPTY_LABEL,
    MISSING_BINDING,
    DUPLICATE_BINDING,
    MULTIPLE_AIM,
    INVALID_SIZE,
    TOGGLE_CONFLICT,
    INVALID_REFERENCE,
    NO_AIM,
    NO_JOYSTICK,
    MODIFIER_ALSO_BOUND,
    OVERLAPPING_CONTROLS,
}

data class ValidationIssue(
    val code: IssueCode,
    val severity: IssueSeverity,
    val controlId: String? = null,
    val detail: String? = null,
)

/** Validação de dados (Seção 13) usada no editor, ao salvar e ao importar. */
object ProfileValidator {
    const val MAX_CONTROLS = 40
    private const val OVERLAP_DISTANCE = 0.02f

    fun validate(profile: MappingProfile): List<ValidationIssue> {
        val issues = mutableListOf<ValidationIssue>()
        val name = profile.name.trim()
        if (name.isEmpty()) issues += error(IssueCode.EMPTY_NAME)
        if (name.length > ProfileOperations.MAX_NAME_LENGTH) issues += error(IssueCode.NAME_TOO_LONG)
        if (profile.controls.size > MAX_CONTROLS) issues += error(IssueCode.TOO_MANY_CONTROLS)
        if (profile.referenceWidth <= 0 || profile.referenceHeight <= 0) issues += error(IssueCode.INVALID_REFERENCE)

        profile.controls.groupBy { it.id }.filterValues { it.size > 1 }.keys.forEach {
            issues += error(IssueCode.DUPLICATE_CONTROL_ID, it)
        }

        profile.controls.forEach { c ->
            if (c.label.isBlank()) issues += error(IssueCode.EMPTY_LABEL, c.id)
            if (c.size.isNaN() || c.size < ControlMapping.MIN_SIZE || c.size > ControlMapping.MAX_SIZE) {
                issues += error(IssueCode.INVALID_SIZE, c.id)
            }
            if (missingBinding(c)) issues += error(IssueCode.MISSING_BINDING, c.id)
        }

        if (profile.controls.count { it.type == ControlType.AIM } > 1) issues += error(IssueCode.MULTIPLE_AIM)
        if (profile.controls.none { it.type == ControlType.AIM }) issues += warning(IssueCode.NO_AIM)
        if (profile.controls.none { it.type == ControlType.JOYSTICK }) issues += warning(IssueCode.NO_JOYSTICK)

        // Entradas exclusivas: primária de TAP e direções de JOYSTICK só podem ter um dono.
        val exclusiveOwners = mutableMapOf<InputSource, String>()
        profile.controls.forEach { c ->
            exclusiveSources(c).forEach { source ->
                val previous = exclusiveOwners.putIfAbsent(source, c.id)
                if (previous != null && previous != c.id) {
                    issues += error(IssueCode.DUPLICATE_BINDING, c.id, "$previous")
                } else if (previous == c.id) {
                    issues += error(IssueCode.DUPLICATE_BINDING, c.id, "mesma entrada em duas direções")
                }
            }
        }
        // Combos: o par (modificador, tecla) é único.
        profile.controls.filter { it.type == ControlType.COMBO }
            .groupBy { it.modifier to it.primary }
            .filterValues { it.size > 1 }
            .values.forEach { group -> group.drop(1).forEach { issues += error(IssueCode.DUPLICATE_BINDING, it.id) } }

        profile.cursorToggleKey?.let { toggle ->
            profile.controls.filter { toggle in it.boundSources() }.forEach {
                issues += error(IssueCode.TOGGLE_CONFLICT, it.id)
            }
        }

        val modifiers = profile.controls.filter { it.type == ControlType.COMBO }.mapNotNull { it.modifier }.toSet()
        profile.controls.filter { it.type == ControlType.TAP && it.primary in modifiers }.forEach {
            issues += warning(IssueCode.MODIFIER_ALSO_BOUND, it.id)
        }

        val positioned = profile.controls
        for (i in positioned.indices) for (j in i + 1 until positioned.size) {
            val a = positioned[i]
            val b = positioned[j]
            if (hypot(a.position.x - b.position.x, a.position.y - b.position.y) < OVERLAP_DISTANCE) {
                issues += warning(IssueCode.OVERLAPPING_CONTROLS, b.id, a.id)
            }
        }
        return issues
    }

    fun hasErrors(issues: List<ValidationIssue>) = issues.any { it.severity == IssueSeverity.ERROR }

    private fun missingBinding(c: ControlMapping): Boolean = when (c.type) {
        ControlType.TAP -> c.primary == null
        ControlType.COMBO -> c.primary == null || c.modifier == null
        ControlType.JOYSTICK -> c.up == null || c.down == null || c.left == null || c.right == null
        ControlType.AIM -> false
    }

    private fun exclusiveSources(c: ControlMapping): List<InputSource> = when (c.type) {
        ControlType.TAP -> listOfNotNull(c.primary)
        ControlType.JOYSTICK -> listOfNotNull(c.up, c.down, c.left, c.right)
        ControlType.COMBO, ControlType.AIM -> emptyList()
    }

    private fun error(code: IssueCode, controlId: String? = null, detail: String? = null) =
        ValidationIssue(code, IssueSeverity.ERROR, controlId, detail)

    private fun warning(code: IssueCode, controlId: String? = null, detail: String? = null) =
        ValidationIssue(code, IssueSeverity.WARNING, controlId, detail)
}

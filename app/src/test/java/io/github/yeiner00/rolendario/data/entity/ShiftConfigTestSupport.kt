package io.github.yeiner00.rolendario.data.entity

/**
 * Copia cambiando el rol original como un rol de dos tramos (los tests son anteriores a los
 * tramos y describen roles de N días de trabajo y M libres).
 */
fun ShiftConfig.copyRole(
    workDays: Int = this.workDays,
    freeDays: Int = this.freeDays,
    referenceDate: String = this.referenceDate,
    referenceType: ReferenceType = this.referenceType,
    workLabel: String = this.workLabel,
    freeLabel: String = this.freeLabel,
    changes: List<ShiftChange> = this.changes
): ShiftConfig = copy(
    base = ShiftPattern(workDays, freeDays, referenceDate, referenceType),
    workLabel = workLabel, freeLabel = freeLabel, changes = changes
)

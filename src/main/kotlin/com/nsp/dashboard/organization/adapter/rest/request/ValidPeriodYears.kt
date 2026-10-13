package com.nsp.dashboard.organization.adapter.rest.request

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import kotlin.reflect.KClass

// não observado: faixa anual segue a decisão D3 (2000..2100).
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [PeriodYearsValidator::class])
annotation class ValidPeriodYears(
    val message: String = "ano deve estar entre 2000 e 2100",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
)
class PeriodYearsValidator : ConstraintValidator<ValidPeriodYears, List<Int?>> {
    override fun isValid(value: List<Int?>?, context: ConstraintValidatorContext): Boolean = value == null || value.all { it != null && it in 2000..2100 }
}

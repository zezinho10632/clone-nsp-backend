package com.nsp.dashboard.notifications.adapter.rest.request

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import kotlin.reflect.KClass

// não observado: impede NaN/infinito antes da autorização, sem limitar crescimento negativo.
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [FiniteNumberValidator::class])
annotation class FiniteNumber(
    val message: String = "deve ser um número finito",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
)
class FiniteNumberValidator : ConstraintValidator<FiniteNumber, Double?> {
    override fun isValid(value: Double?, context: ConstraintValidatorContext) = value == null || value.isFinite()
}

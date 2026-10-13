package com.nsp.dashboard.organization.adapter.rest.request

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import java.util.UUID
import kotlin.reflect.KClass

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [PeriodSectorsValidator::class])
annotation class ValidPeriodSectors(
    val message: String = "setores não devem conter valores nulos",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
)
class PeriodSectorsValidator : ConstraintValidator<ValidPeriodSectors, List<UUID?>> {
    override fun isValid(value: List<UUID?>?, context: ConstraintValidatorContext): Boolean = value == null || value.all { it != null }
}

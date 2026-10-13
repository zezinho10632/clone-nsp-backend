package com.nsp.dashboard.organization.adapter.rest.request

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import kotlin.reflect.KClass

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [PeriodMonthRangeValidator::class])
annotation class ValidPeriodMonthRange(
    val message: String = "mês final deve ser maior ou igual ao mês inicial",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
)
class PeriodMonthRangeValidator : ConstraintValidator<ValidPeriodMonthRange, CreatePeriodsRequest> {
    override fun isValid(value: CreatePeriodsRequest?, context: ConstraintValidatorContext): Boolean {
        if (value == null || value.endMonth >= value.startMonth) return true
        context.disableDefaultConstraintViolation()
        context.buildConstraintViolationWithTemplate(context.defaultConstraintMessageTemplate).addPropertyNode("endMonth").addConstraintViolation()
        return false
    }
}

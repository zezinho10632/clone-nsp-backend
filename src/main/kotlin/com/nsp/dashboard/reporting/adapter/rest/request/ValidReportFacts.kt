package com.nsp.dashboard.reporting.adapter.rest.request

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import tools.jackson.databind.JsonNode
import kotlin.reflect.KClass

@Target(AnnotationTarget.FIELD, AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [ReportFactsValidator::class])
annotation class ValidReportFacts(
    val message: String = "deve ser um objeto JSON de até 48 KB e profundidade até 8",
    val groups: Array<KClass<*>> = [], val payload: Array<KClass<out Payload>> = [],
)
class ReportFactsValidator : ConstraintValidator<ValidReportFacts, JsonNode> {
    override fun isValid(value: JsonNode?, context: ConstraintValidatorContext): Boolean {
        if (value == null) return true
        fun depth(node: JsonNode, level: Int): Boolean {
            if (!node.isContainer) return true
            if (level > 8) return false
            return node.all { depth(it, level + 1) }
        }
        return value.isObject && depth(value, 1) && value.toString().toByteArray(Charsets.UTF_8).size <= 48 * 1024
    }
}

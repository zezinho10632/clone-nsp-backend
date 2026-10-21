package com.nsp.dashboard.identity.adapter.rest.request

import io.swagger.v3.oas.annotations.media.Schema

/** Explicit null restores inheritance; an omitted property is rejected. */
data class SetUserScreenAccessRequest(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) @param:com.fasterxml.jackson.annotation.JsonProperty(value = "allowed", required = true) val allowed: Boolean?)

package com.nsp.dashboard.identity.adapter.rest.request

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import io.swagger.v3.oas.annotations.media.Schema

data class SetRoleScreenAccessRequest(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    @param:JsonProperty(value = "allowed", required = true)
    @param:JsonSetter(nulls = Nulls.FAIL)
    val allowed: Boolean,
)

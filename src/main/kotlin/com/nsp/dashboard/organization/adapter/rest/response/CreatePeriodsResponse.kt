package com.nsp.dashboard.organization.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.util.UUID

@JsonPropertyOrder("created", "ignored", "failed", "years", "sectors", "createdIds")
data class CreatePeriodsResponse(val created: Int, val ignored: Int, val failed: List<String>, val years: List<Int>, val sectors: List<String>, val createdIds: List<UUID>)

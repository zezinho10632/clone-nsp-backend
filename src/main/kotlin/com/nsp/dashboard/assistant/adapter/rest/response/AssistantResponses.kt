package com.nsp.dashboard.assistant.adapter.rest.response

data class AssistantSourceResponse(val area: String, val title: String, val route: String?)
data class AssistantAnswerResponse(val status: String, val text: String?, val sources: List<AssistantSourceResponse>, val provider: String?, val model: String?)

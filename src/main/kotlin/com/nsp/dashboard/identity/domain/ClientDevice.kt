package com.nsp.dashboard.identity.domain

/**
 * O que o aparelho informou ao entrar ou renovar a sessão. Tudo é opcional e vem de quem chama: serve para a pessoa
 * reconhecer o aparelho na lista, não para autorizar nada.
 */
data class ClientDevice(
    /** Id aleatório guardado no navegador; junta os logins feitos no mesmo aparelho. */
    val deviceId: String?,
    val userAgent: String?,
    val ip: String?,
) {
    companion object {
        val UNKNOWN = ClientDevice(null, null, null)

        const val USER_AGENT_MAX = 512
        const val IP_MAX = 64
        private val DEVICE_ID = Regex("^[A-Za-z0-9_-]{8,64}$")

        /** Normaliza o que veio de fora: corta no tamanho da coluna e descarta o que não tem o formato esperado. */
        fun of(deviceId: String?, userAgent: String?, ip: String?) = ClientDevice(
            deviceId = deviceId?.trim()?.takeIf(DEVICE_ID::matches),
            userAgent = userAgent?.trim()?.take(USER_AGENT_MAX)?.ifEmpty { null },
            ip = ip?.trim()?.take(IP_MAX)?.ifEmpty { null },
        )
    }
}

/** Nome legível do aparelho ("Chrome · Windows") a partir do User-Agent. É uma leitura aproximada, só para exibição. */
object DeviceLabel {
    const val UNIDENTIFIED = "Aparelho não identificado"

    fun of(userAgent: String?): String {
        if (userAgent.isNullOrBlank()) return UNIDENTIFIED
        val browser = browser(userAgent) ?: return "Programa (não é navegador)"
        return system(userAgent)?.let { "$browser · $it" } ?: browser
    }

    // A ordem importa: Edge, Opera e Samsung também dizem "Chrome"; todo Chrome também diz "Safari".
    private fun browser(agent: String): String? = when {
        "Edg/" in agent || "EdgA/" in agent || "EdgiOS/" in agent -> "Edge"
        "OPR/" in agent -> "Opera"
        "SamsungBrowser/" in agent -> "Samsung Internet"
        "Firefox/" in agent || "FxiOS/" in agent -> "Firefox"
        "Chrome/" in agent || "CriOS/" in agent -> "Chrome"
        "Safari/" in agent -> "Safari"
        else -> null
    }

    private fun system(agent: String): String? = when {
        "iPad" in agent -> "iPad"
        "iPhone" in agent -> "iPhone"
        "Android" in agent -> if ("Mobile" in agent) "celular Android" else "tablet Android"
        "Windows" in agent -> "Windows"
        "CrOS" in agent -> "ChromeOS"
        "Mac OS X" in agent || "Macintosh" in agent -> "Mac"
        "Linux" in agent -> "Linux"
        else -> null
    }
}

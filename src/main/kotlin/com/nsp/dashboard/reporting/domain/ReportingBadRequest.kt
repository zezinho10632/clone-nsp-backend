package com.nsp.dashboard.reporting.domain

import com.nsp.dashboard.shared.domain.DomainException

// não observado: mensagem genérica do servidor para valores de query inválidos.
class ReportingBadRequest : DomainException("BAD_REQUEST", "Requisição inválida")

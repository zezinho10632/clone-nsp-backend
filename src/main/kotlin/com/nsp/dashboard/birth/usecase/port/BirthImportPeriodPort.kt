package com.nsp.dashboard.birth.usecase.port

interface BirthImportPeriodPort { fun closed(competence: String, lock: Boolean): Boolean }

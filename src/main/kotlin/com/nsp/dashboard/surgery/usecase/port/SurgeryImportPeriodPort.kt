package com.nsp.dashboard.surgery.usecase.port

interface SurgeryImportPeriodPort { fun closed(sector: String, competence: String, lock: Boolean): Boolean }

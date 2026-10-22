package com.nsp.dashboard.surgery.usecase.port

import com.nsp.dashboard.surgery.domain.SurgeryChecklist
interface SurgeryRepositoryPort {
    fun list(): List<SurgeryChecklist>
    fun get(id: String): SurgeryChecklist?
    fun save(checklist: SurgeryChecklist)
}

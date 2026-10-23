package com.nsp.dashboard.birth.usecase.port

import com.nsp.dashboard.birth.domain.BirthChecklist
interface BirthRepositoryPort {
    fun list(): List<BirthChecklist>
    fun get(id: String): BirthChecklist?
    fun save(checklist: BirthChecklist)
}

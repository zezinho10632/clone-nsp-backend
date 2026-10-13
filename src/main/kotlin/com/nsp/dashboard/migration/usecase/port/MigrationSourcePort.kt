package com.nsp.dashboard.migration.usecase.port

import com.nsp.dashboard.migration.domain.MigrationArchive
import java.nio.file.Path

interface MigrationSourcePort {
    fun read(directory: Path): MigrationArchive
}

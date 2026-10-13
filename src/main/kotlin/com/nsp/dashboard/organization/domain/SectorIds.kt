package com.nsp.dashboard.organization.domain

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID

/** RFC 9562 UUID v5, namespace DNS. Renomear nunca recalcula a identidade. */
object SectorIds {
    private val namespace = UUID.fromString("6ba7b810-9dad-11d1-80b4-00c04fd430c8")
    fun fromName(name: String): UUID {
        val bytes = ByteBuffer.allocate(16).putLong(namespace.mostSignificantBits).putLong(namespace.leastSignificantBits).array()
        val digest = MessageDigest.getInstance("SHA-1")
        digest.update(bytes)
        val hash = digest.digest(OrganizationNames.normalize(name).toByteArray(Charsets.UTF_8))
        hash[6] = ((hash[6].toInt() and 0x0f) or 0x50).toByte()
        hash[8] = ((hash[8].toInt() and 0x3f) or 0x80).toByte()
        val buffer = ByteBuffer.wrap(hash)
        return UUID(buffer.long, buffer.long)
    }
}

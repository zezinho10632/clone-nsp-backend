package com.nsp.dashboard.assistant.adapter.persistence

import com.nsp.dashboard.assistant.domain.SupportRequest
import com.nsp.dashboard.assistant.domain.SupportRequestStatus
import com.nsp.dashboard.assistant.usecase.port.SupportRequestPort
import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.sql.Timestamp
import java.util.UUID

class JdbcSupportRequests(private val jdbc: NamedParameterJdbcTemplate) : SupportRequestPort {
    private val mapper = RowMapper { rs, _ ->
        SupportRequest(rs.getObject("id", UUID::class.java), rs.getObject("requested_by", UUID::class.java), rs.getString("requested_by_name"),
            rs.getTimestamp("requested_at").toInstant(), rs.getString("screen"), rs.getString("message"), rs.getString("conversation"),
            SupportRequestStatus.valueOf(rs.getString("status")), rs.getObject("resolved_by", UUID::class.java), rs.getString("resolved_by_name"),
            rs.getTimestamp("resolved_at")?.toInstant())
    }

    override fun save(request: SupportRequest) {
        jdbc.update("""INSERT INTO assistant_support_requests(id, requested_by, requested_by_name, requested_at, screen, message, conversation, status)
            VALUES (:id, :by, :name, :at, :screen, :message, :conversation, 'OPEN')""", mapOf("id" to request.id, "by" to request.requestedBy,
            "name" to request.requestedByName, "at" to Timestamp.from(request.requestedAt), "screen" to request.screen, "message" to request.message,
            "conversation" to request.conversation))
    }

    override fun find(id: UUID) = jdbc.query("SELECT * FROM assistant_support_requests WHERE id = :id", mapOf("id" to id), mapper).firstOrNull()

    override fun update(request: SupportRequest) {
        jdbc.update("""UPDATE assistant_support_requests SET status = :status, resolved_by = :by, resolved_by_name = :name, resolved_at = :at WHERE id = :id""",
            mapOf("id" to request.id, "status" to request.status.name, "by" to request.resolvedBy, "name" to request.resolvedByName,
                "at" to request.resolvedAt?.let(Timestamp::from)))
    }

    override fun list(status: SupportRequestStatus?, limit: Int) = jdbc.query(
        "SELECT * FROM assistant_support_requests ${if (status != null) "WHERE status = :status" else ""} ORDER BY requested_at DESC LIMIT :limit",
        mapOf("status" to status?.name, "limit" to limit), mapper)
}

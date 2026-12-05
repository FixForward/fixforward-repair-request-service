package com.fixforward.repairrequest.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.fixforward.repairrequest.entity.RepairRequestEventOutboxEntry;

public interface RepairRequestEventOutboxRepository
        extends JpaRepository<RepairRequestEventOutboxEntry, UUID> {

    Optional<RepairRequestEventOutboxEntry> findByEventTypeAndRepairRequestId(
            String eventType, UUID repairRequestId);

    @Query(value = """
            SELECT * FROM repair_request_event_outbox
            WHERE published_at IS NULL AND next_attempt_at <= :now
            ORDER BY created_at ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<RepairRequestEventOutboxEntry> findNextDueForUpdate(
            @Param("now") Instant now);
}

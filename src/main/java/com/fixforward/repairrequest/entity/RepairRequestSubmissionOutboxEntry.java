package com.fixforward.repairrequest.entity;

import java.time.Instant;
import java.util.UUID;

import tools.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "repair_request_submission_outbox")
public class RepairRequestSubmissionOutboxEntry {
    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "repair_request_id", nullable = false, updatable = false, unique = true)
    private UUID repairRequestId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "event_payload", nullable = false, columnDefinition = "jsonb", updatable = false)
    private JsonNode eventPayload;

    @Column(name = "publish_attempts", nullable = false)
    private int publishAttempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "last_error_code", length = 100)
    private String lastErrorCode;

    protected RepairRequestSubmissionOutboxEntry() {}

    public RepairRequestSubmissionOutboxEntry(
            UUID eventId, UUID repairRequestId, JsonNode eventPayload, Instant now) {
        this.eventId = eventId;
        this.repairRequestId = repairRequestId;
        this.eventPayload = eventPayload.deepCopy();
        this.nextAttemptAt = now;
        this.createdAt = now;
    }

    public void markPublished(Instant at) {
        this.publishedAt = at;
        this.lastErrorCode = null;
    }

    public void recordFailure(Instant nextAttempt, String errorCode) {
        this.publishAttempts++;
        this.nextAttemptAt = nextAttempt;
        this.lastErrorCode = errorCode;
    }

    public UUID getEventId() { return eventId; }
    public UUID getRepairRequestId() { return repairRequestId; }
    public JsonNode getEventPayload() { return eventPayload.deepCopy(); }
    public int getPublishAttempts() { return publishAttempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public String getLastErrorCode() { return lastErrorCode; }
}
package com.fixforward.repairrequest.entity;

import java.time.Instant;
import java.util.UUID;

import tools.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "repair_request_event_outbox",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_repair_request_ready_event",
                columnNames = {"event_type", "repair_request_id"}
        )
)
public class RepairRequestEventOutboxEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "event_id", nullable = false, unique = true, updatable = false)
    private UUID eventId;

    @Column(name = "event_type", nullable = false, length = 100, updatable = false)
    private String eventType;

    @Column(name = "routing_key", nullable = false, length = 180, updatable = false)
    private String routingKey;

    @Column(name = "repair_request_id", nullable = false, updatable = false)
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

    protected RepairRequestEventOutboxEntry() {
    }

    public RepairRequestEventOutboxEntry(
            UUID eventId,
            String eventType,
            String routingKey,
            UUID repairRequestId,
            JsonNode eventPayload,
            Instant now) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.routingKey = routingKey;
        this.repairRequestId = repairRequestId;
        this.eventPayload = eventPayload.deepCopy();
        this.publishAttempts = 0;
        this.nextAttemptAt = now;
        this.createdAt = now;
    }

    public void markPublished(Instant at) {
        publishedAt = at;
        lastErrorCode = null;
    }

    public void recordPublishFailure(Instant nextAttempt, String errorCode) {
        publishAttempts++;
        nextAttemptAt = nextAttempt;
        lastErrorCode = errorCode;
    }

    public UUID getId() { return id; }
    public UUID getEventId() { return eventId; }
    public String getEventType() { return eventType; }
    public String getRoutingKey() { return routingKey; }
    public UUID getRepairRequestId() { return repairRequestId; }
    public JsonNode getEventPayload() { return eventPayload.deepCopy(); }
    public int getPublishAttempts() { return publishAttempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public String getLastErrorCode() { return lastErrorCode; }
}
package com.example.dukapos.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sync_operation_logs")
public class SyncOperationLog {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "business_id", nullable = false)
    private UUID businessId;

    @Column(name = "client_operation_id", nullable = false, unique = true)
    private UUID clientOperationId;

    @Column(name = "operation_type", nullable = false)
    private String operationType;

    @Column(name = "actor_user_id", nullable = false)
    private UUID actorUserId;

    @Column(nullable = false)
    private String status; // APPLIED | DUPLICATE_REPLAY | CONFLICT | REJECTED

    @Column(name = "result_ref_id")
    private UUID resultRefId;

    @Column(name = "detail_message")
    private String detailMessage;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getBusinessId() { return businessId; }
    public void setBusinessId(UUID businessId) { this.businessId = businessId; }
    public UUID getClientOperationId() { return clientOperationId; }
    public void setClientOperationId(UUID clientOperationId) { this.clientOperationId = clientOperationId; }
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }
    public UUID getActorUserId() { return actorUserId; }
    public void setActorUserId(UUID actorUserId) { this.actorUserId = actorUserId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UUID getResultRefId() { return resultRefId; }
    public void setResultRefId(UUID resultRefId) { this.resultRefId = resultRefId; }
    public String getDetailMessage() { return detailMessage; }
    public void setDetailMessage(String detailMessage) { this.detailMessage = detailMessage; }
    public Instant getProcessedAt() { return processedAt; }
}

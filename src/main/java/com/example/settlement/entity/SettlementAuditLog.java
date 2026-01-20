package com.example.settlement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "settlement_audit_log", indexes = {
        @Index(name = "idx_audit_entity_id", columnList = "entity_id"),
        @Index(name = "idx_audit_context_id", columnList = "context_id"),
        @Index(name = "idx_audit_timestamp", columnList = "timestamp")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SettlementAuditLog {
    
    @Id
    @Column(length = 36)
    private String id;
    
    @Column(name = "entity_id", length = 36, nullable = false)
    private String entityId;
    
    @Column(name = "context_id", length = 36)
    private String contextId;
    
    @Column(name = "settlement_mid")
    private Integer settlementMid;
    
    @Column(length = 50, nullable = false)
    private String action;
    
    @Column(length = 500)
    private String message;
    
    @Column(nullable = false)
    private Instant timestamp;
}

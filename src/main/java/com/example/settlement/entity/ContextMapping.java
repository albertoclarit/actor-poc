package com.example.settlement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "context_mapping")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContextMapping {
    
    @Id
    @Column(name = "context_id", length = 36)
    private String contextId;
    
    @Column(name = "settlement_mid", nullable = false)
    private Integer settlementMid;
    
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}

package com.example.settlement.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Value;
import lombok.With;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Value
@Builder
@With
public class SettlementContext implements Serializable {
    
    private static final long serialVersionUID = 1L;
    public static final int MAX_BUCKET_SIZE = 5;
    
    String contextId;
    SettlementState state;
    List<SettlementItem> items;
    Instant createdAt;
    Instant updatedAt;
    String settledTransactionId;
    
    @JsonCreator
    public SettlementContext(
            @JsonProperty("contextId") String contextId,
            @JsonProperty("state") SettlementState state,
            @JsonProperty("items") List<SettlementItem> items,
            @JsonProperty("createdAt") Instant createdAt,
            @JsonProperty("updatedAt") Instant updatedAt,
            @JsonProperty("settledTransactionId") String settledTransactionId) {
        this.contextId = contextId;
        this.state = state;
        this.items = items != null ? Collections.unmodifiableList(new ArrayList<>(items)) : Collections.emptyList();
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.settledTransactionId = settledTransactionId;
    }
    
    public static SettlementContext create(String contextId) {
        Instant now = Instant.now();
        return SettlementContext.builder()
                .contextId(contextId)
                .state(SettlementState.CREATED)
                .items(new ArrayList<>())
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
    
    public SettlementContext addItem(SettlementItem item) {
        List<SettlementItem> newItems = new ArrayList<>(this.items);
        newItems.add(item);
        
        SettlementState newState = newItems.size() >= MAX_BUCKET_SIZE 
                ? SettlementState.FOR_SETTLEMENT 
                : this.state;
        
        return this.withItems(newItems)
                   .withState(newState)
                   .withUpdatedAt(Instant.now());
    }
    
    public SettlementContext markSettled(String transactionId) {
        return this.withState(SettlementState.SETTLED)
                   .withSettledTransactionId(transactionId)
                   .withUpdatedAt(Instant.now());
    }
    
    public BigDecimal getTotalAmount() {
        return items.stream()
                .map(SettlementItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    
    public boolean isFull() {
        return items.size() >= MAX_BUCKET_SIZE;
    }
    
    public boolean isReadyForSettlement() {
        return state == SettlementState.FOR_SETTLEMENT;
    }
}

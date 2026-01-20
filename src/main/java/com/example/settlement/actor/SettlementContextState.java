package com.example.settlement.actor;

import com.example.settlement.domain.SettlementContext;
import com.example.settlement.domain.SettlementItem;
import com.example.settlement.domain.SettlementState;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Value;
import lombok.With;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Value
@With
public class SettlementContextState implements Serializable {
    
    private static final long serialVersionUID = 1L;
    public static final int MAX_BUCKET_SIZE = 5;
    
    String contextId;
    SettlementState state;
    List<SettlementItem> items;
    Instant createdAt;
    Instant updatedAt;
    String settledTransactionId;
    String lastError;
    
    @JsonCreator
    public SettlementContextState(
            @JsonProperty("contextId") String contextId,
            @JsonProperty("state") SettlementState state,
            @JsonProperty("items") List<SettlementItem> items,
            @JsonProperty("createdAt") Instant createdAt,
            @JsonProperty("updatedAt") Instant updatedAt,
            @JsonProperty("settledTransactionId") String settledTransactionId,
            @JsonProperty("lastError") String lastError) {
        this.contextId = contextId;
        this.state = state;
        this.items = items != null ? Collections.unmodifiableList(new ArrayList<>(items)) : Collections.emptyList();
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.settledTransactionId = settledTransactionId;
        this.lastError = lastError;
    }
    
    public static SettlementContextState empty() {
        return new SettlementContextState(null, null, Collections.emptyList(), null, null, null, null);
    }
    
    public static SettlementContextState create(String contextId, Instant createdAt) {
        return new SettlementContextState(
                contextId,
                SettlementState.CREATED,
                new ArrayList<>(),
                createdAt,
                createdAt,
                null,
                null
        );
    }
    
    public boolean isEmpty() {
        return contextId == null;
    }
    
    public SettlementContextState addItem(SettlementItem item, Instant addedAt) {
        List<SettlementItem> newItems = new ArrayList<>(this.items);
        newItems.add(item);
        return this.withItems(newItems).withUpdatedAt(addedAt);
    }
    
    public SettlementContextState transitionToForSettlement(Instant changedAt) {
        return this.withState(SettlementState.FOR_SETTLEMENT).withUpdatedAt(changedAt);
    }
    
    public SettlementContextState markSettled(String transactionId, Instant settledAt) {
        return this.withState(SettlementState.SETTLED)
                   .withSettledTransactionId(transactionId)
                   .withUpdatedAt(settledAt);
    }
    
    public SettlementContextState markFailed(String error, Instant failedAt) {
        return this.withLastError(error).withUpdatedAt(failedAt);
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
    
    public boolean isSettled() {
        return state == SettlementState.SETTLED;
    }
    
    public SettlementContext toSettlementContext() {
        return SettlementContext.builder()
                .contextId(contextId)
                .state(state)
                .items(items)
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .settledTransactionId(settledTransactionId)
                .build();
    }
}

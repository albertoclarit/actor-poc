package com.example.settlement.actor;

import com.example.settlement.domain.SettlementItem;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Value;

import java.io.Serializable;
import java.time.Instant;

public sealed interface SettlementContextEvent extends Serializable {
    
    @Value
    final class ContextCreated implements SettlementContextEvent {
        private static final long serialVersionUID = 1L;
        String contextId;
        Instant createdAt;
        
        @JsonCreator
        public ContextCreated(
                @JsonProperty("contextId") String contextId,
                @JsonProperty("createdAt") Instant createdAt) {
            this.contextId = contextId;
            this.createdAt = createdAt;
        }
    }
    
    @Value
    final class ItemAdded implements SettlementContextEvent {
        private static final long serialVersionUID = 1L;
        SettlementItem item;
        Instant addedAt;
        int newItemCount;
        
        @JsonCreator
        public ItemAdded(
                @JsonProperty("item") SettlementItem item,
                @JsonProperty("addedAt") Instant addedAt,
                @JsonProperty("newItemCount") int newItemCount) {
            this.item = item;
            this.addedAt = addedAt;
            this.newItemCount = newItemCount;
        }
    }
    
    @Value
    final class StateChangedToForSettlement implements SettlementContextEvent {
        private static final long serialVersionUID = 1L;
        Instant changedAt;
        
        @JsonCreator
        public StateChangedToForSettlement(@JsonProperty("changedAt") Instant changedAt) {
            this.changedAt = changedAt;
        }
    }
    
    @Value
    final class SettlementSucceeded implements SettlementContextEvent {
        private static final long serialVersionUID = 1L;
        String transactionId;
        Instant settledAt;
        
        @JsonCreator
        public SettlementSucceeded(
                @JsonProperty("transactionId") String transactionId,
                @JsonProperty("settledAt") Instant settledAt) {
            this.transactionId = transactionId;
            this.settledAt = settledAt;
        }
    }
    
    @Value
    final class SettlementFailed implements SettlementContextEvent {
        private static final long serialVersionUID = 1L;
        String errorMessage;
        Instant failedAt;
        
        @JsonCreator
        public SettlementFailed(
                @JsonProperty("errorMessage") String errorMessage,
                @JsonProperty("failedAt") Instant failedAt) {
            this.errorMessage = errorMessage;
            this.failedAt = failedAt;
        }
    }
}

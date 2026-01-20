package com.example.settlement.actor;

import org.apache.pekko.actor.typed.ActorRef;
import com.example.settlement.domain.SettlementContext;
import com.example.settlement.domain.SettlementItem;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Value;

import java.io.Serializable;

public sealed interface SettlementContextCommand extends Serializable {
    
    @Value
    final class AddItem implements SettlementContextCommand {
        private static final long serialVersionUID = 1L;
        SettlementItem item;
        String bucketId;
        ActorRef<AddItemResponse> replyTo;
        
        @JsonCreator
        public AddItem(
                @JsonProperty("item") SettlementItem item,
                @JsonProperty("bucketId") String bucketId,
                @JsonProperty("replyTo") ActorRef<AddItemResponse> replyTo) {
            this.item = item;
            this.bucketId = bucketId;
            this.replyTo = replyTo;
        }
    }
    
    @Value
    final class GetState implements SettlementContextCommand {
        private static final long serialVersionUID = 1L;
        ActorRef<GetStateResponse> replyTo;
        
        @JsonCreator
        public GetState(@JsonProperty("replyTo") ActorRef<GetStateResponse> replyTo) {
            this.replyTo = replyTo;
        }
    }
    
    @Value
    final class TriggerSettlement implements SettlementContextCommand {
        private static final long serialVersionUID = 1L;
        ActorRef<SettlementResponse> replyTo;
        
        @JsonCreator
        public TriggerSettlement(@JsonProperty("replyTo") ActorRef<SettlementResponse> replyTo) {
            this.replyTo = replyTo;
        }
    }
    
    @Value
    final class SettlementCompleted implements SettlementContextCommand {
        private static final long serialVersionUID = 1L;
        String transactionId;
        boolean success;
        String errorMessage;
    }
    
    // Responses
    sealed interface Response extends Serializable {}
    
    @Value
    final class AddItemResponse implements Response {
        private static final long serialVersionUID = 1L;
        boolean success;
        String contextId;
        String message;
        SettlementContext context;
        
        @JsonCreator
        public AddItemResponse(
                @JsonProperty("success") boolean success,
                @JsonProperty("contextId") String contextId,
                @JsonProperty("message") String message,
                @JsonProperty("context") SettlementContext context) {
            this.success = success;
            this.contextId = contextId;
            this.message = message;
            this.context = context;
        }
    }
    
    @Value
    final class GetStateResponse implements Response {
        private static final long serialVersionUID = 1L;
        SettlementContext context;
        
        @JsonCreator
        public GetStateResponse(@JsonProperty("context") SettlementContext context) {
            this.context = context;
        }
    }
    
    @Value
    final class SettlementResponse implements Response {
        private static final long serialVersionUID = 1L;
        boolean success;
        String transactionId;
        String message;
        
        @JsonCreator
        public SettlementResponse(
                @JsonProperty("success") boolean success,
                @JsonProperty("transactionId") String transactionId,
                @JsonProperty("message") String message) {
            this.success = success;
            this.transactionId = transactionId;
            this.message = message;
        }
    }
}

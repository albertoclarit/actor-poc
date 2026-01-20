package com.example.settlement.service;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.javadsl.AskPattern;
import com.example.settlement.actor.SettlementBucketManager;
import com.example.settlement.actor.SettlementContextCommand;
import com.example.settlement.domain.SettlementContext;
import com.example.settlement.domain.SettlementItem;
import com.example.settlement.dto.AddSettlementItemRequest;
import com.example.settlement.dto.AddSettlementItemResponse;
import com.example.settlement.dto.SettlementContextResponse;
import com.example.settlement.entity.ContextMapping;
import com.example.settlement.entity.SettlementAuditLog;
import com.example.settlement.repository.ContextMappingRepository;
import com.example.settlement.repository.SettlementAuditLogRepository;
import com.github.f4b6a3.uuid.UuidCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletionStage;

@Service
public class SettlementService {
    
    private static final Logger log = LoggerFactory.getLogger(SettlementService.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    
    private final ActorRef<SettlementBucketManager.Command> bucketManager;
    private final org.apache.pekko.actor.typed.ActorSystem<?> actorSystem;
    private final SettlementAuditLogRepository auditLogRepository;
    private final ContextMappingRepository contextMappingRepository;
    
    public SettlementService(
            ActorRef<SettlementBucketManager.Command> bucketManager,
            org.apache.pekko.actor.typed.ActorSystem<Void> actorSystem,
            SettlementAuditLogRepository auditLogRepository,
            ContextMappingRepository contextMappingRepository) {
        this.bucketManager = bucketManager;
        this.actorSystem = actorSystem;
        this.auditLogRepository = auditLogRepository;
        this.contextMappingRepository = contextMappingRepository;
    }
    
    public CompletionStage<AddSettlementItemResponse> addSettlementItem(AddSettlementItemRequest request) {
        log.info("Processing settlement item request for MID: {}", request.getSettlementMid());
        
        // Create SettlementItem with UUIDv7
        SettlementItem item = SettlementItem.builder()
                .id(UuidCreator.getTimeOrderedEpoch().toString())
                .settlementMid(request.getSettlementMid())
                .transactionDatetime(request.getTransactionDatetime())
                .amount(request.getAmount())
                .createdAt(Instant.now())
                .build();
        
        // Audit log - request received
        logAudit(item.getId(), "ITEM_RECEIVED_ER", "Settlement item received", null, request.getSettlementMid());
        
        return AskPattern.<SettlementBucketManager.Command, SettlementContextCommand.AddItemResponse>ask(
                bucketManager,
                replyTo -> new SettlementBucketManager.AddSettlementItem(item, replyTo),
                TIMEOUT,
                actorSystem.scheduler()
        ).thenApply(response -> {
            // Audit log - processing result
            if (response.isSuccess()) {
                logAudit(item.getId(), "ITEM_ADDED", 
                        "Item added to context: " + response.getContextId(), 
                        response.getContextId(), request.getSettlementMid());
                
                // Save context mapping (contextId -> settlementMid)
                saveContextMapping(response.getContextId(), request.getSettlementMid());
                
                if (response.getContext() != null && response.getContext().isReadyForSettlement()) {
                    logAudit(response.getContextId(), "CONTEXT_FOR_SETTLEMENT", 
                            "Context ready for settlement", response.getContextId(), request.getSettlementMid());
                }
            } else {
                logAudit(item.getId(), "ITEM_FAILED", response.getMessage(), response.getContextId(), request.getSettlementMid());
            }
            
            return AddSettlementItemResponse.builder()
                    .success(response.isSuccess())
                    .itemId(item.getId())
                    .contextId(response.getContextId())
                    .message(response.getMessage())
                    .context(response.getContext() != null ? toResponse(response.getContext()) : null)
                    .build();
        });
    }
    
    public CompletionStage<SettlementContextResponse> getContext(String contextId) {
        log.info("Getting settlement context: {}", contextId);
        
        // Lookup settlementMid from context mapping, fallback to audit log
        String entityId = contextMappingRepository.findByContextId(contextId)
                .map(mapping -> String.valueOf(mapping.getSettlementMid()))
                .orElseGet(() -> {
                    // Fallback: lookup from audit log for pre-existing contexts
                    Integer midFromAudit = auditLogRepository.findSettlementMidByContextId(contextId);
                    if (midFromAudit != null) {
                        log.info("Found settlementMid from audit log for contextId {}: {}", contextId, midFromAudit);
                        return String.valueOf(midFromAudit);
                    }
                    return contextId; // last resort fallback
                });
        
        log.info("Resolved contextId {} to entityId {}", contextId, entityId);
        
        return AskPattern.<SettlementBucketManager.Command, SettlementContextCommand.GetStateResponse>ask(
                bucketManager,
                replyTo -> new SettlementBucketManager.GetContext(entityId, replyTo),
                TIMEOUT,
                actorSystem.scheduler()
        ).thenApply(response -> {
            if (response.getContext() == null) {
                return null;
            }
            return toResponse(response.getContext());
        });
    }
    
    public CompletionStage<SettlementContextCommand.SettlementResponse> triggerSettlement(String contextId) {
        log.info("Triggering settlement for context: {}", contextId);
        
        logAudit(contextId, "SETTLEMENT_TRIGGERED", "Manual settlement triggered", contextId, null);
        
        return AskPattern.<SettlementBucketManager.Command, SettlementContextCommand.SettlementResponse>ask(
                bucketManager,
                replyTo -> new SettlementBucketManager.TriggerSettlement(contextId, replyTo),
                Duration.ofSeconds(30),
                actorSystem.scheduler()
        ).thenApply(response -> {
            if (response.isSuccess()) {
                logAudit(contextId, "SETTLEMENT_SUCCESS", 
                        "Settlement completed: " + response.getTransactionId(), contextId, null);
            } else {
                logAudit(contextId, "SETTLEMENT_FAILED", response.getMessage(), contextId, null);
            }
            return response;
        });
    }
    
    public CompletionStage<String> getCurrentBucketId() {
        return AskPattern.ask(
                bucketManager,
                SettlementBucketManager.GetCurrentBucketId::new,
                TIMEOUT,
                actorSystem.scheduler()
        ).thenApply(SettlementBucketManager.CurrentBucketIdResponse::getBucketId);
    }
    
    private SettlementContextResponse toResponse(SettlementContext context) {
        return SettlementContextResponse.builder()
                .contextId(context.getContextId())
                .state(context.getState().name())
                .items(context.getItems())
                .itemCount(context.getItems().size())
                .totalAmount(context.getTotalAmount())
                .createdAt(context.getCreatedAt())
                .updatedAt(context.getUpdatedAt())
                .settledTransactionId(context.getSettledTransactionId())
                .build();
    }
    
    private void logAudit(String entityId, String action, String message, String contextId, Integer settlementMid) {
        try {
            SettlementAuditLog auditLog = SettlementAuditLog.builder()
                    .id(UuidCreator.getTimeOrderedEpoch().toString())
                    .entityId(entityId)
                    .contextId(contextId)
                    .settlementMid(settlementMid)
                    .action(action)
                    .message(message)
                    .timestamp(Instant.now())
                    .build();
            auditLogRepository.save(auditLog);
        } catch (Exception e) {
            log.error("Failed to save audit log", e);
        }
    }
    
    private void saveContextMapping(String contextId, Integer settlementMid) {
        try {
            if (contextId == null) return;
            // Only save if not already exists
            if (contextMappingRepository.findByContextId(contextId).isEmpty()) {
                ContextMapping mapping = ContextMapping.builder()
                        .contextId(contextId)
                        .settlementMid(settlementMid)
                        .createdAt(Instant.now())
                        .build();
                contextMappingRepository.save(mapping);
                log.info("Saved context mapping: {} -> MID {}", contextId, settlementMid);
            }
        } catch (Exception e) {
            log.error("Failed to save context mapping", e);
        }
    }
}

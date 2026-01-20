package com.example.settlement.controller;

import com.example.settlement.dto.AddSettlementItemRequest;
import com.example.settlement.dto.AddSettlementItemResponse;
import com.example.settlement.dto.SettlementContextResponse;
import com.example.settlement.dto.TriggerSettlementResponse;
import com.example.settlement.entity.SettlementAuditLog;
import com.example.settlement.repository.SettlementAuditLogRepository;
import com.example.settlement.service.SettlementService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.InetAddress;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;

@RestController
@RequestMapping("/api/v1/settlements")
public class SettlementController {
    
    private static final Logger log = LoggerFactory.getLogger(SettlementController.class);
    
    private final SettlementService settlementService;
    private final SettlementAuditLogRepository auditLogRepository;
    
    public SettlementController(SettlementService settlementService, 
                                SettlementAuditLogRepository auditLogRepository) {
        this.settlementService = settlementService;
        this.auditLogRepository = auditLogRepository;
    }
    
    @PostMapping("/items")
    public CompletionStage<ResponseEntity<AddSettlementItemResponse>> addSettlementItem(
            @Valid @RequestBody AddSettlementItemRequest request) {
        
        log.info("Received settlement item request: MID={}, amount={}", 
                request.getSettlementMid(), request.getAmount());
        
        return settlementService.addSettlementItem(request)
                .thenApply(response -> {
                    if (response.isSuccess()) {
                        return ResponseEntity.ok(response);
                    } else {
                        return ResponseEntity.badRequest().body(response);
                    }
                });
    }
    
    @GetMapping("/contexts/{contextId}")
    public CompletionStage<ResponseEntity<SettlementContextResponse>> getContext(
            @PathVariable String contextId) {
        
        log.info("Getting settlement context: {}", contextId);
        
        return settlementService.getContext(contextId)
                .thenApply(response -> {
                    if (response == null) {
                        return ResponseEntity.notFound().build();
                    }
                    return ResponseEntity.ok(response);
                });
    }
    
    @PostMapping("/contexts/{contextId}/settle")
    public CompletionStage<ResponseEntity<TriggerSettlementResponse>> triggerSettlement(
            @PathVariable String contextId) {
        
        log.info("Triggering settlement for context: {}", contextId);
        
        return settlementService.triggerSettlement(contextId)
                .thenApply(response -> {
                    TriggerSettlementResponse result = TriggerSettlementResponse.builder()
                            .success(response.isSuccess())
                            .contextId(contextId)
                            .transactionId(response.getTransactionId())
                            .message(response.getMessage())
                            .build();
                    
                    if (response.isSuccess()) {
                        return ResponseEntity.ok(result);
                    } else {
                        return ResponseEntity.badRequest().body(result);
                    }
                });
    }
    
    @GetMapping("/current-bucket")
    public CompletionStage<ResponseEntity<String>> getCurrentBucketId() {
        return settlementService.getCurrentBucketId()
                .thenApply(bucketId -> ResponseEntity.ok(bucketId));
    }
    
    @GetMapping("/contexts")
    public ResponseEntity<List<String>> listContexts() {
        log.info("Listing all settlement contexts");
        List<String> contextIds = auditLogRepository.findDistinctContextIds();
        return ResponseEntity.ok(contextIds);
    }
    
    @GetMapping("/audit/{entityId}")
    public ResponseEntity<List<SettlementAuditLog>> getAuditLogs(@PathVariable String entityId) {
        List<SettlementAuditLog> logs = auditLogRepository.findByEntityIdOrderByTimestampDesc(entityId);
        return ResponseEntity.ok(logs);
    }
    
    @GetMapping("/audit/context/{contextId}")
    public ResponseEntity<List<SettlementAuditLog>> getAuditLogsByContext(@PathVariable String contextId) {
        List<SettlementAuditLog> logs = auditLogRepository.findByContextIdOrderByTimestampDesc(contextId);
        return ResponseEntity.ok(logs);
    }
    
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("timestamp", Instant.now().toString());
        try {
            InetAddress localhost = InetAddress.getLocalHost();
            health.put("hostname", localhost.getHostName());
            health.put("ipAddress", localhost.getHostAddress());
        } catch (Exception e) {
            health.put("hostname", "unknown");
            health.put("ipAddress", "unknown");
        }
        return ResponseEntity.ok(health);
    }
}

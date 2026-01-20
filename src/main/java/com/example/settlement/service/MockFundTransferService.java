package com.example.settlement.service;

import com.example.settlement.domain.SettlementContext;
import com.github.f4b6a3.uuid.UuidCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

@Service
public class MockFundTransferService implements FundTransferService {
    
    private static final Logger log = LoggerFactory.getLogger(MockFundTransferService.class);
    
    @Override
    public CompletionStage<FundTransferResult> transferFunds(SettlementContext context) {
        return CompletableFuture.supplyAsync(() -> {
            log.info("Initiating fund transfer for context: {}, amount: {}, items: {}",
                    context.getContextId(),
                    context.getTotalAmount(),
                    context.getItems().size());
            
            // Simulate network delay
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            
            // Generate a transaction ID using UUIDv7
            String transactionId = UuidCreator.getTimeOrderedEpoch().toString();
            
            log.info("Fund transfer completed for context: {}, transactionId: {}",
                    context.getContextId(), transactionId);
            
            return new FundTransferResult(
                    true,
                    transactionId,
                    "Fund transfer completed successfully"
            );
        });
    }
}

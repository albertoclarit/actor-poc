package com.example.settlement.service;

import com.example.settlement.domain.SettlementContext;
import lombok.Value;

import java.util.concurrent.CompletionStage;

public interface FundTransferService {
    
    CompletionStage<FundTransferResult> transferFunds(SettlementContext context);
    
    @Value
    class FundTransferResult {
        boolean success;
        String transactionId;
        String message;
    }
}

package com.example.settlement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerSettlementResponse {
    private boolean success;
    private String contextId;
    private String transactionId;
    private String message;
}

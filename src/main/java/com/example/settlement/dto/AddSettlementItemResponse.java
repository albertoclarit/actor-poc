package com.example.settlement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddSettlementItemResponse {
    private boolean success;
    private String itemId;
    private String contextId;
    private String message;
    private SettlementContextResponse context;
}

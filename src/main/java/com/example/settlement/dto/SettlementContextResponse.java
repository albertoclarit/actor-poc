package com.example.settlement.dto;

import com.example.settlement.domain.SettlementItem;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SettlementContextResponse {
    private String contextId;
    private String state;
    private List<SettlementItem> items;
    private int itemCount;
    private BigDecimal totalAmount;
    private Instant createdAt;
    private Instant updatedAt;
    private String settledTransactionId;
}

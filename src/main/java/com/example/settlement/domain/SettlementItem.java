package com.example.settlement.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Value;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

@Value
@Builder
public class SettlementItem implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    String id;
    Integer settlementMid;
    Instant transactionDatetime;
    BigDecimal amount;
    Instant createdAt;
    
    @JsonCreator
    public SettlementItem(
            @JsonProperty("id") String id,
            @JsonProperty("settlementMid") Integer settlementMid,
            @JsonProperty("transactionDatetime") Instant transactionDatetime,
            @JsonProperty("amount") BigDecimal amount,
            @JsonProperty("createdAt") Instant createdAt) {
        this.id = id;
        this.settlementMid = settlementMid;
        this.transactionDatetime = transactionDatetime;
        this.amount = amount;
        this.createdAt = createdAt;
    }
}

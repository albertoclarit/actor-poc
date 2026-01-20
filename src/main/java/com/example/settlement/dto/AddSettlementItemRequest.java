package com.example.settlement.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddSettlementItemRequest {
    
    @NotNull(message = "Settlement MID is required")
    @Min(value = 100000000, message = "Settlement MID must be a 9-digit integer")
    @Max(value = 999999999, message = "Settlement MID must be a 9-digit integer")
    private Integer settlementMid;
    
    @NotNull(message = "Transaction datetime is required")
    private Instant transactionDatetime;
    
    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    @Digits(integer = 15, fraction = 2, message = "Amount must have at most 15 integer digits and 2 decimal places")
    private BigDecimal amount;
}

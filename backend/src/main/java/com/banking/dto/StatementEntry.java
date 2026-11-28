package com.banking.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StatementEntry(Long transactionId, UUID referenceNumber, Instant createdAt,
                             String type, String direction, BigDecimal amount,
                             String description, BigDecimal runningBalance) {
}
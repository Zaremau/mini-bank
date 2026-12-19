package com.minibank.kafka;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record TransactionEvent (
        UUID id,
        Long fromAccountId,
        Long toAccountId,
        BigDecimal amount,
        String status,
        LocalDateTime timestamp
){}


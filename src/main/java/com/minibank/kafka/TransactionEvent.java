package com.minibank.kafka;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionEvent (
        Long fromAccountId,
        Long toAccountId,
        BigDecimal amount,
        String status,
        LocalDateTime timestamp
){}


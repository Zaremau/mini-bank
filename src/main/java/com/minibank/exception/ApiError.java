package com.minibank.exception;

import java.time.LocalDateTime;

public record ApiError(String message, String code, LocalDateTime timestamp) {
    public ApiError(String message, String code) {
        this(message, code, LocalDateTime.now());
    }
}

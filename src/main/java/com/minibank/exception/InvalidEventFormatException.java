package com.minibank.exception;

public class InvalidEventFormatException extends RuntimeException {
    public InvalidEventFormatException(String message) {
        super(message);
    }

    public InvalidEventFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}


package com.minibank.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InsufficientFundsException.class)
    public ResponseEntity<ApiError> handleInsufficientFundsException(InsufficientFundsException e){
        ApiError error = new ApiError(e.getMessage(), "INSUFFICIENT_FUNDS");
        return  ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<ApiError> handleAccountNotFoundException(AccountNotFoundException e){
        ApiError error = new ApiError(e.getMessage(), "ACCOUNT_NOT_FOUND");
        return  ResponseEntity.status(HttpStatusCode.valueOf(404)).body(error);
    }

    @ExceptionHandler(ClientNotFoundException.class)
    public ResponseEntity<ApiError> handleClientNotFoundException(ClientNotFoundException e){
        ApiError error = new ApiError(e.getMessage(), "CLIENT_NOT_FOUND");
        return  ResponseEntity.status(HttpStatusCode.valueOf(404)).body(error);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgumentException(IllegalArgumentException e){
        ApiError error = new ApiError(e.getMessage(), "ILLEGAL_ARGUMENT");
        return  ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiError> handleIllegalStateException(IllegalStateException e) {
        ApiError error = new ApiError(e.getMessage(), "CONFLICT");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }


    @ExceptionHandler(KafkaPublishException.class)
    public ResponseEntity<ApiError> handelKafkaPublishException(KafkaPublishException e){
        ApiError error = new ApiError(e.getMessage(), "SERVICE_UNAVAILABLE");
        return ResponseEntity.status(HttpStatusCode.valueOf(503)).body(error);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGenericException(Exception e) {
        e.printStackTrace();
        ApiError error = new ApiError("Internal server error", "INTERNAL_ERROR");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }
}

package com.minibank.controller;

import com.minibank.dto.TransferRequest;
import com.minibank.service.TransferService;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/transfer")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    public ResponseEntity<Void> transfer(@RequestBody TransferRequest request){

        Long fromAccountId = request.fromAccountId();
        Long toAccountId = request.toAccountId();
        BigDecimal amount = request.amount();

        transferService.transfer(fromAccountId, toAccountId, amount);
        return ResponseEntity.status(HttpStatusCode.valueOf(200)).build();
    }
}

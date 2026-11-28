package com.minibank.controller;

import com.minibank.dto.AccountResponse;
import com.minibank.dto.OpenAccountRequest;
import com.minibank.service.AccountService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> openAccount(@RequestBody OpenAccountRequest request) {
        if (request.accountNumber() == null || request.accountNumber().isBlank()
                || request.clientId() == null) {
            throw new IllegalArgumentException("Поля accountNumber и clientId обязательны");
        }

        AccountResponse account = accountService.openAccount(request.clientId(), request.accountNumber());
        return ResponseEntity.status(HttpStatus.CREATED).body(account);
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountResponse> getAccount(@PathVariable Long accountId){
        AccountResponse account = accountService.getAccount(accountId);
        return ResponseEntity.ok(account);
    }
}

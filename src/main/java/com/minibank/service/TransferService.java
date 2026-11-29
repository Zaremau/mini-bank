package com.minibank.service;

import com.minibank.model.Account;
import com.minibank.model.Transaction;
import com.minibank.repo.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
public class TransferService {

    private final AccountService accountService;
    private final TransactionRepository transactionRepository;

    public TransferService(AccountService accountService, TransactionRepository transactionRepository) {
        this.accountService = accountService;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public void transfer(Long fromAccountId, Long toAccountId, BigDecimal amount) {
        if (fromAccountId == null || toAccountId == null || amount == null) {
            throw new IllegalArgumentException("Поля fromAccountId, toAccountId и amount обязательны");
        }
        if (fromAccountId.equals(toAccountId)) {
            throw new IllegalArgumentException("Перевод поддерживается только между разными счетами");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Сумма перевода должна быть положительной");
        }

        Account fromAccount = accountService.getAccountEntity(fromAccountId);
        Account toAccount = accountService.getAccountEntity(toAccountId);

        accountService.withdraw(fromAccountId, amount);
        accountService.deposit(toAccountId, amount);

        transactionRepository.save(new Transaction(null, fromAccount, amount.negate(), "TRANSFER_OUT", LocalDateTime.now()));
        transactionRepository.save(new Transaction(null, toAccount, amount, "TRANSFER_IN", LocalDateTime.now()));
    }
}

package com.minibank.service;

import com.minibank.config.TransferProperties;
import com.minibank.kafka.TransactionEvent;
import com.minibank.kafka.TransactionEventProducer;
import com.minibank.model.Account;
import com.minibank.model.Transaction;
import com.minibank.repo.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class TransferService {

    private final AccountService accountService;
    private final TransactionRepository transactionRepository;
    private final TransferProperties transferProperties;
    private final TransactionEventProducer eventProducer;

    public TransferService(AccountService accountService, TransactionRepository transactionRepository, TransferProperties transferProperties, TransactionEventProducer eventProducer) {
        this.accountService = accountService;
        this.transactionRepository = transactionRepository;
        this.transferProperties = transferProperties;
        this.eventProducer = eventProducer;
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

        if(amount.compareTo(transferProperties.getMaxTransferAmount()) > 0){
            throw new IllegalArgumentException(
                    "Сумма перевода " + amount + " превышает максимально допустимую " +
                            transferProperties.getMaxTransferAmount());
        }

        Account fromAccount = accountService.getAccountEntity(fromAccountId);
        Account toAccount = accountService.getAccountEntity(toAccountId);

        accountService.withdraw(fromAccountId, amount);
        accountService.deposit(toAccountId, amount);

        transactionRepository.save(new Transaction(null, fromAccount, amount.negate(), "TRANSFER_OUT", LocalDateTime.now()));
        transactionRepository.save(new Transaction(null, toAccount, amount, "TRANSFER_IN", LocalDateTime.now()));

        eventProducer.sendTransferEvent(new TransactionEvent(
                UUID.randomUUID(),
                fromAccountId,
                toAccountId,
                amount,
                "SUCCESS",
                LocalDateTime.now()
        ));
    }
}

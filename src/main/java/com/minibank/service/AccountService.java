package com.minibank.service;

import com.minibank.dto.AccountResponse;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.exception.ClientNotFoundException;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repo.AccountRepository;
import com.minibank.repo.ClientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final ClientRepository clientRepository;

    public AccountService(AccountRepository accountRepository, ClientRepository clientRepository) {
        this.accountRepository = accountRepository;
        this.clientRepository = clientRepository;
    }

    @Transactional
    public AccountResponse openAccount(Long clientId, String accountNumber) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new ClientNotFoundException("Клиент с id=" + clientId + " не найден"));

        Account account = new Account(null, client, accountNumber, BigDecimal.ZERO);
        accountRepository.save(account);
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(Long accountId) {
        return AccountResponse.from(getAccountEntity(accountId));
    }

    @Transactional
    public void deposit(Long accountId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Сумма пополнения должна быть больше нуля");
        }
        Account account = getAccountEntity(accountId);
        account.setBalance(account.getBalance().add(amount));
    }

    @Transactional
    public void withdraw(Long accountId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Сумма снятия должна быть больше нуля");
        }
        Account account = getAccountEntity(accountId);
        if (account.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(
                    "Недостаточно средств на счёте " + accountId +
                            ": баланс " + account.getBalance() + ", требуется " + amount);
        }
        account.setBalance(account.getBalance().subtract(amount));
    }

    Account getAccountEntity(Long accountId) {
        return accountRepository.findByIdWithClientId(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Не удалось найти счёт: ID не найден " + accountId));
    }
}

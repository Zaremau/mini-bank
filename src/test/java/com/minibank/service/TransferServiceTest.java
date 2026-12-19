package com.minibank.service;

import com.minibank.config.TransferProperties;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.kafka.TransactionEventProducer;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.model.Transaction;
import com.minibank.repo.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class TransferServiceTest {

    @Mock
    private AccountService accountService;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private TransferProperties transferProperties;
    @Mock
    private TransactionEventProducer transactionEventProducer;

    @InjectMocks
    private TransferService transferService;

    private Long fromAccountId;
    private Long toAccountId;
    private Account fromAccount;
    private Account toAccount;

    @BeforeEach
    void setUp() {
        fromAccountId = 1L;
        toAccountId = 2L;
        BigDecimal initialBalance = new BigDecimal("1000.00");

        fromAccount = new Account(fromAccountId, new Client(), "40817810000000000001", initialBalance);
        toAccount = new Account(toAccountId, new Client(), "40817810000000000002", initialBalance);
    }

    @Test
    @DisplayName("Должен выполнить перевод и сохранить две транзакции при валидных данных")
    void transfer_whenValidRequest_transfersMoneyAndSavesTransactions() {
       BigDecimal amount = new BigDecimal("350.0");
       when(transferProperties.getMaxTransferAmount()).thenReturn(new BigDecimal("1000.0"));
       when(accountService.getAccountEntity(fromAccountId)).thenReturn(fromAccount);
       when(accountService.getAccountEntity(toAccountId)).thenReturn(toAccount);

       transferService.transfer(fromAccountId, toAccountId, amount);

       verify(accountService).withdraw(fromAccountId, amount);
       verify(accountService).deposit(toAccountId, amount);

        ArgumentCaptor<Transaction> transactionArgumentCaptor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository, times(2)).save(transactionArgumentCaptor.capture());
        verify(transactionEventProducer).sendTransferEvent(any());

        List<Transaction> transactions = transactionArgumentCaptor.getAllValues();
        Transaction outTransaction = transactions.get(0);
        Transaction inTransaction = transactions.get(1);

        assertEquals(fromAccount, outTransaction.getAccount());
        assertEquals(0, new BigDecimal("-350.0").compareTo(outTransaction.getAmount()));
        assertEquals("TRANSFER_OUT", outTransaction.getType());

        assertEquals(toAccount, inTransaction.getAccount());
        assertEquals(0, new BigDecimal("350.0").compareTo(inTransaction.getAmount()));
        assertEquals("TRANSFER_IN", inTransaction.getType());
    }

    @Test
    @DisplayName("Должен выбросить IllegalArgumentException при превышении порога крупного перевода")
    void transfer_whenAmountExceedsMaxLimit_throwsIllegalArgumentException(){
        BigDecimal maxLimit = new BigDecimal("1000.00");
        BigDecimal amount = new BigDecimal("1350.00");
        when(transferProperties.getMaxTransferAmount()).thenReturn(maxLimit);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> transferService.transfer(fromAccountId, toAccountId, amount));

        assertTrue(exception.getMessage().contains("превышает максимально допустимую"));
        verifyNoInteractions(accountService);
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("Должен пробросить AccountNotFoundException, если один из счетов не найден")
    void transfer_whenAccountNotFound_throwsAccountNotFoundException() {
        BigDecimal amount = new BigDecimal("350.00");
        when(accountService.getAccountEntity(fromAccountId)).thenThrow(new AccountNotFoundException("Не удалось найти счёт: ID не найден " + fromAccountId));
        when(transferProperties.getMaxTransferAmount()).thenReturn(new BigDecimal("1000.00"));
        assertThrows(
                AccountNotFoundException.class,
                () -> transferService.transfer(fromAccountId, toAccountId, amount)
        );

        verify(accountService, never()).withdraw(any(), any());
        verify(accountService, never()).deposit(any(), any());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("Должен пробросить InsufficientFundsException и не начислять средства при нехватке денег")
    void transfer_whenInsufficientFunds_throwsInsufficientFundsException() {
        BigDecimal amount = new BigDecimal("700.00");
        when(transferProperties.getMaxTransferAmount()).thenReturn(new BigDecimal("1000.00"));
        when(accountService.getAccountEntity(fromAccountId)).thenReturn(fromAccount);
        when(accountService.getAccountEntity(toAccountId)).thenReturn(toAccount);

        doThrow(new InsufficientFundsException("Недостаточно средств"))
                .when(accountService).withdraw(fromAccountId, amount);

        assertThrows(
                InsufficientFundsException.class,
                () -> transferService.transfer(fromAccountId, toAccountId, amount)
        );

        verify(accountService, never()).deposit(any(), any());
        verifyNoInteractions(transactionRepository);
    }
}

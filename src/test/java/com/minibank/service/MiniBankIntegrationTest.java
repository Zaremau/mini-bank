package com.minibank.service;

import com.minibank.kafka.TransactionEventConsumer;
import com.minibank.kafka.TransactionEventProducer;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repo.AccountRepository;
import com.minibank.repo.ClientRepository;
import com.minibank.repo.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
public class MiniBankIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @MockitoSpyBean
    private AccountService accountService;

    @MockitoBean
    private TransactionEventProducer eventProducer;

    @MockitoBean
    private TransactionEventConsumer eventConsumer;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();
        clientRepository.deleteAllInBatch();

        Client client = clientRepository.save(new Client(null, "Иван Иванов", "ivan@test.ru"));

        BigDecimal initialBalance = new BigDecimal("1000.00");
        accountRepository.save(new Account(null, client, "40817810000000000001", initialBalance));
        accountRepository.save(new Account(null, client, "40817810000000000002", initialBalance));
    }

    @Test
    @DisplayName("Должен выполнить перевод между счетами, обновить балансы и сохранить транзакции")
    void transfer_whenValidRequest_shouldTransferMoneyAndSaveTransactions() throws Exception {
        List<Account> accounts = accountRepository.findAll();
        Account fromAccount = accounts.get(0);
        Account toAccount = accounts.get(1);

        BigDecimal expectedBalanceFromAccount = new BigDecimal("650.00");
        BigDecimal expectedBalanceToAccount = new BigDecimal("1350.00");

        String requestBody = """
           {
                "fromAccountId": %d,
                "toAccountId": %d,
                "amount": 350.00
           }
           """.formatted(fromAccount.getId(), toAccount.getId());

        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        Account updatedFrom = accountRepository.findById(fromAccount.getId()).orElseThrow();
        Account updatedTo = accountRepository.findById(toAccount.getId()).orElseThrow();

        assertEquals(0, expectedBalanceFromAccount.compareTo(updatedFrom.getBalance()));
        assertEquals(0, expectedBalanceToAccount.compareTo(updatedTo.getBalance()));
        assertEquals(2, transactionRepository.count());
    }

    @Test
    @DisplayName("Должен вернуть 409 Conflict и не менять балансы, если на счете отправителя недостаточно средств")
    void transfer_whenInsufficientFunds_shouldReturnConflictAndNotChangeBalances() throws Exception {
        List<Account> accounts = accountRepository.findAll();
        Account fromAccount = accounts.get(0);
        Account toAccount = accounts.get(1);

        BigDecimal expectedBalanceFromAccount = new BigDecimal("1000.00");
        BigDecimal expectedBalanceToAccount = new BigDecimal("1000.00");

        String requestBody = """
           {
                "fromAccountId": %d,
                "toAccountId": %d,
                "amount": 1350.00
           }
           """.formatted(fromAccount.getId(), toAccount.getId());

        mockMvc.perform(post("/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().is(409));

        Account updatedFrom = accountRepository.findById(fromAccount.getId()).orElseThrow();
        Account updatedTo = accountRepository.findById(toAccount.getId()).orElseThrow();

        assertEquals(0, expectedBalanceFromAccount.compareTo(updatedFrom.getBalance()));
        assertEquals(0, expectedBalanceToAccount.compareTo(updatedTo.getBalance()));
        assertEquals(0, transactionRepository.count());
    }

    @Test
    @DisplayName("Должен откатить списание с первого счета, если при зачислении на второй произошел сбой")
    void transfer_whenDepositFailsMidway_shouldRollbackWithdrawal() throws Exception {
        List<Account> accounts = accountRepository.findAll();
        Account fromAccount = accounts.get(0);
        Account toAccount = accounts.get(1);
        BigDecimal amount = new BigDecimal("350.00");


        doThrow(new RuntimeException("Сбой БД при зачислении"))
                .when(accountService).deposit(toAccount.getId(), amount);

        String requestBody = """
           {
                "fromAccountId": %d,
                "toAccountId": %d,
                "amount": 350.00
           }
           """.formatted(fromAccount.getId(), toAccount.getId());


        mockMvc.perform(post("/transfer")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(requestBody))
                .andExpect(status().isInternalServerError());

        Account updatedFrom = accountRepository.findById(fromAccount.getId()).orElseThrow();
        Account updatedTo = accountRepository.findById(toAccount.getId()).orElseThrow();

        assertEquals(0, new BigDecimal("1000.00").compareTo(updatedFrom.getBalance()));
        assertEquals(0, new BigDecimal("1000.00").compareTo(updatedTo.getBalance()));
        assertEquals(0, transactionRepository.count());
    }

    @Test
    @DisplayName("Должен вернуть 404 и не менять баланс отправителя, если счет получателя не найден")
    void transfer_whenToAccountNotFound_shouldReturnNotFoundAndNotChangeBalance() throws Exception {
        List<Account> accounts = accountRepository.findAll();
        Account fromAccount = accounts.get(0);
        Long nonExistentAccountId = 999999L;

        String requestBody = """
           {
                "fromAccountId": %d,
                "toAccountId": %d,
                "amount": 350.00
           }
           """.formatted(fromAccount.getId(), nonExistentAccountId);

        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isNotFound());

        Account updatedFrom = accountRepository.findById(fromAccount.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("1000.00").compareTo(updatedFrom.getBalance()));
        assertEquals(0, transactionRepository.count());
    }
}

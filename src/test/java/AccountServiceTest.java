import com.minibank.exception.ClientNotFoundException;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repo.AccountRepository;
import com.minibank.repo.ClientRepository;
import com.minibank.service.AccountService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AccountServiceTest {

    //AccountService (открытие счета без клиента, списание при нехватке/достатке средств),

    @Mock
    AccountRepository accountRepository;
    @Mock
    ClientRepository clientRepository;

    @InjectMocks
    AccountService accountService;


    @Test
    @DisplayName("Должен выбросить исключение при открытии счета для несуществующего клиента")
    void openAccount_whenClientNotFound_throwsClientNotFoundException() {

        Long nonExistentClientId = 99999999L;
        String accountNumber = "240947225934298374";

        when(clientRepository.findById(nonExistentClientId)).thenReturn(Optional.empty());

        ClientNotFoundException exception = assertThrows(
                ClientNotFoundException.class,
                () -> accountService.openAccount(nonExistentClientId, accountNumber)
        );

        assertEquals("Клиент с id=" + nonExistentClientId + " не найден", exception.getMessage());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("Должен списать средства со счета, если баланса достаточно")
    void withdraw_whenSufficientFunds_decreasesBalance() {
        Long accountId = 1L;
        BigDecimal initialBalance = new BigDecimal("1000.00");
        BigDecimal withdrawAmount = new BigDecimal("350.50");
        BigDecimal expectedBalance = new BigDecimal("649.50");

        Account account = new Account(accountId, new Client(), "40817810000000000001", initialBalance);
        when(accountRepository.findByIdWithClientId(accountId)).thenReturn(Optional.of(account));

        accountService.withdraw(accountId, withdrawAmount);

        assertEquals(0, expectedBalance.compareTo(account.getBalance()));
    }

    @Test
    @DisplayName("Должен выбросить InsufficientFundsException при нехватке средств")
    void withdraw_whenInsufficientFunds_throwsInsufficientFundsException() {
        Long accountId = 1L;
        BigDecimal initialBalance = new BigDecimal("100.00");
        BigDecimal withdrawAmount = new BigDecimal("500.00");

        Account account = new Account(accountId, new Client(), "40817810000000000001", initialBalance);
        when(accountRepository.findByIdWithClientId(accountId)).thenReturn(Optional.of(account));

        InsufficientFundsException exception = assertThrows(
                InsufficientFundsException.class,
                () -> accountService.withdraw(accountId, withdrawAmount)
        );

        assertEquals(
                "Недостаточно средств на счёте " + accountId + ": баланс 100.00, требуется 500.00",
                exception.getMessage()
        );
        assertEquals(0, initialBalance.compareTo(account.getBalance()));
    }
}

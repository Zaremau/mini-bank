import com.minibank.dto.ClientWithAccountsResponse;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repo.ClientRepository;
import com.minibank.service.AccountService;
import com.minibank.service.ClientService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ClientServiceTest {

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private AccountService accountService;

    @InjectMocks
    private ClientService clientService;

    @Test
    @DisplayName("Должен вернуть клиента со счетами, обращаясь только к ClientRepository")
    void getClientsWithAccounts_whenClientExists_returnsClientWithAccounts(){
        Long clientId = 1L;
        Client client = new Client(clientId, "Иван Иванов", "ivan@example.com");
        Account account = new Account(2L, client, "4528000000000000001", new BigDecimal("500.0"));
        client.getAccounts().add(account);

        when(clientRepository.findClientWithAccounts(clientId)).thenReturn(Optional.of(client));

        ClientWithAccountsResponse response = clientService.getClientWithAccounts(clientId);

        assertNotNull(response);
        assertEquals(clientId, response.id());
        assertEquals(1, response.accounts().size());

        verify(clientRepository).findClientWithAccounts(clientId);
        verifyNoMoreInteractions(clientRepository);
        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Должен удалить счет из коллекции клиента через ClientRepository без вызова AccountService")
    void removeAccountFromClient_whenAccountExists_removeAccount(){
        Long clientId = 1L;
        Client client = new Client(clientId, "Иван Иванов", "ivan@example.com");
        Account account = new Account(2L, client, "4528000000000000001", new BigDecimal("500.0"));
        client.getAccounts().add(account);

        when(clientRepository.findClientWithAccounts(clientId)).thenReturn(Optional.of(client));

        clientService.removeAccountFromClient(clientId, account.getId());

        assertTrue(client.getAccounts().isEmpty());
        verify(clientRepository).findClientWithAccounts(clientId);
        verifyNoMoreInteractions(clientRepository);
        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Должен выбросить AccountNotFoundException, если удаляемый счет не найден у клиента")
    void removeAccountFromClient_whenAccountNotFound_throwsAccountNotFoundException(){
        Long clientId = 1L;
        Client client = new Client(clientId, "Иван Иванов", "ivan@example.com");
        Long nonExistentAccountId = 34L;

        when(clientRepository.findClientWithAccounts(clientId)).thenReturn(Optional.of(client));


        AccountNotFoundException exception = assertThrows(AccountNotFoundException.class,
                () -> clientService.removeAccountFromClient(clientId, nonExistentAccountId));

        assertEquals("Счёт с ID " + nonExistentAccountId + " не найден",exception.getMessage());

        verify(clientRepository).findClientWithAccounts(clientId);
        verifyNoMoreInteractions(clientRepository);
        verifyNoInteractions(accountService);
    }

    @Test
    @DisplayName("Должен выбросить IllegalStateException при регистрации клиента с существующим email")
    void registerClient_whenEmailAlreadyExists_throwsIllegalStateException(){
        String email = "ivan@example.com";

        when(clientRepository.existsByEmail(email)).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> clientService.registerClient("Ivan", "ivan@example.com"));


        verify(clientRepository).existsByEmail(email);
        verify(clientRepository, never()).save(any());
        verifyNoMoreInteractions(clientRepository);
        verifyNoInteractions(accountService);
    }
}

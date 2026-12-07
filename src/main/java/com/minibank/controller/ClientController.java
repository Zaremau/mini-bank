package com.minibank.controller;

import com.minibank.dto.ClientResponse;
import com.minibank.dto.ClientWithAccountsResponse;
import com.minibank.dto.RegisterClientRequest;
import com.minibank.service.ClientService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController()
@RequestMapping("/clients")
public class ClientController {

    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    @PostMapping()
    public ResponseEntity<ClientResponse> registerClient(@RequestBody RegisterClientRequest request) {
        ClientResponse client = clientService.registerClient(request.name(), request.email());
        return ResponseEntity.status(HttpStatus.CREATED).body(client);

    }

    @GetMapping("/{id}")
    public ResponseEntity<ClientResponse> getClient(@PathVariable Long id){
       return ResponseEntity.ok(clientService.getClient(id));
    }

    @GetMapping("/{id}/details")
    public ResponseEntity<ClientWithAccountsResponse> getClientWithAccounts(@PathVariable Long id) {
        ClientWithAccountsResponse client = clientService.getClientWithAccounts(id);
        return ResponseEntity.status(HttpStatusCode.valueOf(200)).body(client);
    }

    @GetMapping
    public ResponseEntity<List<ClientResponse>> getAllClients() {
        List<ClientResponse> clients = clientService.getAllClients();
        return ResponseEntity.status(HttpStatusCode.valueOf(200)).body(clients);
    }

    @GetMapping("/details")
    public ResponseEntity<List<ClientWithAccountsResponse>> getAllClientsWithAccounts() {
        List<ClientWithAccountsResponse> clients = clientService.getAllClientsWithAccounts();
        return ResponseEntity.status(HttpStatusCode.valueOf(200)).body(clients);
    }

    @DeleteMapping("/{clientId}/accounts/{accountId}")
    public ResponseEntity<Void> removeAccountFromClient(@PathVariable Long clientId, @PathVariable Long accountId) {
        clientService.removeAccountFromClient(clientId, accountId);
        return ResponseEntity.noContent().build();
    }
}

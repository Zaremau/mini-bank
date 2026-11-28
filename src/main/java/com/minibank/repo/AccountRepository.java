package com.minibank.repo;

import com.minibank.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    @Query("select a from Account a join fetch a.client where a.id = :id")
    Optional<Account> findByIdWithClientId(Long id);
}

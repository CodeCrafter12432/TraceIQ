package com.example.banking;

import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;

@Repository
public class AccountRepository {
    private final Map<String, Account> fixtures = Map.of(
            "SYNTH-01", new Account("SYNTH-01", null),
            "SYNTH-02", new Account("SYNTH-02", "standard"));

    public Optional<Account> find(String reference) {
        return Optional.ofNullable(fixtures.get(reference));
    }
}

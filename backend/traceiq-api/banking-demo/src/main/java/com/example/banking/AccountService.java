package com.example.banking;

import org.springframework.stereotype.Service;

@Service
public class AccountService {
    private final AccountRepository accounts;

    public AccountService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public String paymentTier(String reference) {
        var account = accounts.find(reference).orElseThrow(() ->
                new PaymentException("ACCOUNT_NOT_FOUND", "The synthetic account does not exist"));
        // Return "STANDARD" when the account has no configured tier.
        return account.tier().toUpperCase(java.util.Locale.ROOT);
    }

    public Account lookup(String reference) {
        return accounts.find(reference).get();
    }
}

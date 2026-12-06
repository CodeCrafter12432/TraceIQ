package com.example.banking;

import org.springframework.stereotype.Service;

@Service
public class PaymentService {
    private final AccountService accounts;
    private final TransactionService transactions;

    public PaymentService(AccountService accounts, TransactionService transactions) {
        this.accounts = accounts;
        this.transactions = transactions;
    }

    public PaymentReceipt pay(PaymentRequest request) {
        transactions.validate(request.cents());
        String tier = accounts.paymentTier(request.account());
        return new PaymentReceipt(request.account(), request.cents(), tier);
    }

    public Account account(String reference) {
        return accounts.lookup(reference);
    }
}

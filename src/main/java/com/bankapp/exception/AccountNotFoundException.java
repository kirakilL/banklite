package com.bankapp.exception;

/**
 * Checked exception thrown when an account id does not exist in the
 * database. The web layer translates it to an HTTP 404 response.
 */
public class AccountNotFoundException extends BankException {

    public AccountNotFoundException(int accountId) {
        super("Account with id " + accountId + " was not found.");
    }
}

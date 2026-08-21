package com.bankapp.exception;

/**
 * Checked exception thrown when a customer id does not exist in the
 * database. The web layer translates it to an HTTP 404 response.
 */
public class CustomerNotFoundException extends BankException {

    public CustomerNotFoundException(int customerId) {
        super("Customer with id " + customerId + " was not found.");
    }
}

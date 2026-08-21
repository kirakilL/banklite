package com.bankapp.exception;

/**
 * Base class for the application's checked business exceptions.
 *
 * Custom exceptions are ordinary classes that use inheritance:
 * extending {@link Exception} makes them CHECKED — the compiler forces
 * every caller to either catch them or declare them with {@code throws}.
 * That is the right fit for business-rule failures (not enough money,
 * record not found) that callers are expected to recover from.
 *
 * Hierarchy (mirrors Java's own Throwable -> Exception -> ... tree):
 *
 *   Exception
 *     └── BankException
 *           ├── InsufficientFundsException
 *           ├── AccountNotFoundException
 *           └── CustomerNotFoundException
 *
 * Because they share this base class, the web layer can write a single
 * {@code catch (BankException e)} when it wants to treat all business
 * failures the same way.
 */
public abstract class BankException extends Exception {

    protected BankException(String message) {
        // super(...) passes the message up to Exception,
        // which is where getMessage() is implemented.
        super(message);
    }
}

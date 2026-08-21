package com.bankapp.model;

/**
 * The fixed set of transaction categories the bank records.
 *
 * An enum is a special class whose instances are known at compile time —
 * using it instead of raw strings means the compiler catches typos like
 * "DEPSOIT" that a String field would happily accept.
 */
public enum TransactionType {
    DEPOSIT,
    WITHDRAWAL,
    TRANSFER_IN,
    TRANSFER_OUT,
    INTEREST
}

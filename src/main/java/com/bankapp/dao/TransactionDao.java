package com.bankapp.dao;

import com.bankapp.model.Transaction;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** DAO contract for the transaction ledger. */
public interface TransactionDao {

    /** CREATE — appends one ledger entry using its own connection. */
    Transaction record(Transaction transaction) throws SQLException;

    /** Overload that participates in the caller's transaction (transfers). */
    Transaction record(Connection conn, Transaction transaction) throws SQLException;

    /** READ — full history for one account (INNER JOIN for the account number). */
    List<Transaction> findByAccountId(int accountId) throws SQLException;

    /** READ — latest entries bank-wide (three-table INNER JOIN). */
    List<Transaction> findRecent(int limit) throws SQLException;
}

package com.bankapp.dao;

import com.bankapp.model.Account;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** DAO contract for accounts. */
public interface AccountDao {

    /** CREATE — inserts the account and fills in the generated id. */
    Account create(Account account) throws SQLException;

    /** READ — every account, with the owner's name joined in. */
    List<Account> findAll() throws SQLException;

    /** READ — one account, or null when the id does not exist. */
    Account findById(int id) throws SQLException;

    /** READ — all accounts belonging to one customer. */
    List<Account> findByCustomerId(int customerId) throws SQLException;

    /** UPDATE — persists a new balance using its own connection. */
    boolean updateBalance(int accountId, double newBalance) throws SQLException;

    /**
     * Overloaded variant that joins an existing connection/transaction —
     * used by transfers so both balance updates commit or roll back
     * together. Same method name, different parameter list: method
     * overloading (compile-time polymorphism).
     */
    boolean updateBalance(Connection conn, int accountId, double newBalance) throws SQLException;
}

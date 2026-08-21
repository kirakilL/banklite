package com.bankapp.dao.jdbc;

import com.bankapp.dao.Database;
import com.bankapp.dao.TransactionDao;
import com.bankapp.model.Transaction;
import com.bankapp.model.TransactionType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** JDBC implementation of {@link TransactionDao}. */
public class JdbcTransactionDao implements TransactionDao {

    @Override
    public Transaction record(Transaction transaction) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return record(conn, transaction);
        }
    }

    /** Overload that runs on the caller's connection (see transfer logic). */
    @Override
    public Transaction record(Connection conn, Transaction transaction) throws SQLException {
        String sql = """
                INSERT INTO transactions
                    (account_id, type, amount, balance_after, description, related_account_id)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, transaction.getAccountId());
            stmt.setString(2, transaction.getType().name()); // enum -> its String name
            stmt.setDouble(3, transaction.getAmount());
            stmt.setDouble(4, transaction.getBalanceAfter());
            stmt.setString(5, transaction.getDescription());
            if (transaction.getRelatedAccountId() != null) {
                stmt.setInt(6, transaction.getRelatedAccountId());
            } else {
                stmt.setNull(6, Types.INTEGER);
            }
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    transaction.setId(keys.getInt(1));
                }
            }
            return transaction;
        }
    }

    /**
     * Deliberately has no ORDER BY: the service layer sorts the list in
     * Java with Collections.sort(...), which uses Transaction's
     * Comparable implementation. (findRecent below shows the SQL-side
     * alternative with ORDER BY.)
     */
    @Override
    public List<Transaction> findByAccountId(int accountId) throws SQLException {
        String sql = """
                SELECT t.id, t.account_id, t.type, t.amount, t.balance_after,
                       t.description, t.related_account_id, t.created_at,
                       a.account_number
                FROM transactions t
                INNER JOIN accounts a ON a.id = t.account_id
                WHERE t.account_id = ?
                """;
        List<Transaction> transactions = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, accountId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    transactions.add(mapRow(rs, false));
                }
            }
        }
        return transactions;
    }

    /**
     * Three-table INNER JOIN: transactions -> accounts -> customers,
     * so each ledger row arrives with the account number and owner name
     * already attached. WHERE-less, ordered and limited in SQL.
     */
    @Override
    public List<Transaction> findRecent(int limit) throws SQLException {
        String sql = """
                SELECT t.id, t.account_id, t.type, t.amount, t.balance_after,
                       t.description, t.related_account_id, t.created_at,
                       a.account_number,
                       c.first_name || ' ' || c.last_name AS owner_name
                FROM transactions t
                INNER JOIN accounts a ON a.id = t.account_id
                INNER JOIN customers c ON c.id = a.customer_id
                ORDER BY t.id DESC
                LIMIT ?
                """;
        List<Transaction> transactions = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, limit);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    transactions.add(mapRow(rs, true));
                }
            }
        }
        return transactions;
    }

    private Transaction mapRow(ResultSet rs, boolean includeOwner) throws SQLException {
        Integer relatedId = rs.getInt("related_account_id");
        if (rs.wasNull()) {
            relatedId = null;
        }

        Transaction t = new Transaction(
                rs.getInt("account_id"),
                TransactionType.valueOf(rs.getString("type")), // String -> enum
                rs.getDouble("amount"),
                rs.getDouble("balance_after"),
                rs.getString("description"),
                relatedId);
        t.setId(rs.getInt("id"));
        t.setCreatedAt(rs.getString("created_at"));
        t.setAccountNumber(rs.getString("account_number"));
        if (includeOwner) {
            t.setOwnerName(rs.getString("owner_name"));
        }
        return t;
    }
}

package com.bankapp.dao.jdbc;

import com.bankapp.dao.AccountDao;
import com.bankapp.dao.Database;
import com.bankapp.model.Account;
import com.bankapp.model.CheckingAccount;
import com.bankapp.model.SavingsAccount;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** JDBC implementation of {@link AccountDao}. */
public class JdbcAccountDao implements AccountDao {

    /**
     * INNER JOIN: pairs each account row with its matching customer row
     * (ON accounts.customer_id = customers.id) so the UI can show the
     * owner's name without a second query.
     */
    private static final String BASE_SELECT = """
            SELECT a.id, a.account_number, a.customer_id, a.account_type,
                   a.balance, a.interest_rate,
                   c.first_name || ' ' || c.last_name AS owner_name
            FROM accounts a
            INNER JOIN customers c ON c.id = a.customer_id
            """;

    @Override
    public Account create(Account account) throws SQLException {
        String sql = """
                INSERT INTO accounts (account_number, customer_id, account_type, balance, interest_rate)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, account.getAccountNumber());
            stmt.setInt(2, account.getCustomerId());
            // Polymorphic call: each subclass reports its own type.
            stmt.setString(3, account.getAccountType());
            stmt.setDouble(4, account.getBalance());

            // instanceof + cast: only savings accounts carry an interest rate.
            if (account instanceof SavingsAccount) {
                SavingsAccount savings = (SavingsAccount) account;
                stmt.setDouble(5, savings.getAnnualInterestRate());
            } else {
                stmt.setNull(5, Types.REAL);
            }

            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    account.setId(keys.getInt(1));
                }
            }
            return account;
        }
    }

    @Override
    public List<Account> findAll() throws SQLException {
        String sql = BASE_SELECT + " ORDER BY a.id";
        List<Account> accounts = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                accounts.add(mapRow(rs));
            }
        }
        return accounts;
    }

    @Override
    public Account findById(int id) throws SQLException {
        String sql = BASE_SELECT + " WHERE a.id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    @Override
    public List<Account> findByCustomerId(int customerId) throws SQLException {
        String sql = BASE_SELECT + " WHERE a.customer_id = ? ORDER BY a.id";
        List<Account> accounts = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, customerId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    accounts.add(mapRow(rs));
                }
            }
        }
        return accounts;
    }

    /** Standalone update: opens (and closes) its own connection. */
    @Override
    public boolean updateBalance(int accountId, double newBalance) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return updateBalance(conn, accountId, newBalance);
        }
    }

    /**
     * Overload used inside multi-statement transactions: the caller owns
     * the connection and decides when to commit or roll back.
     */
    @Override
    public boolean updateBalance(Connection conn, int accountId, double newBalance) throws SQLException {
        String sql = "UPDATE accounts SET balance = ? WHERE id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDouble(1, newBalance);
            stmt.setInt(2, accountId);
            return stmt.executeUpdate() == 1;
        }
    }

    /**
     * Row mapper as a polymorphic factory: the account_type column decides
     * which concrete class to construct, but the method returns the
     * abstract type Account. Callers hold Account references and get
     * subclass behavior automatically.
     */
    private Account mapRow(ResultSet rs) throws SQLException {
        String type = rs.getString("account_type");
        String number = rs.getString("account_number");
        int customerId = rs.getInt("customer_id");
        double balance = rs.getDouble("balance");

        Account account;
        if ("SAVINGS".equals(type)) {
            double rate = rs.getDouble("interest_rate");
            if (rs.wasNull()) {
                rate = SavingsAccount.DEFAULT_ANNUAL_RATE;
            }
            account = new SavingsAccount(number, customerId, balance, rate);
        } else {
            account = new CheckingAccount(number, customerId, balance);
        }
        account.setId(rs.getInt("id"));
        account.setOwnerName(rs.getString("owner_name"));
        return account;
    }
}

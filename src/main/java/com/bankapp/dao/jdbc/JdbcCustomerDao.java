package com.bankapp.dao.jdbc;

import com.bankapp.dao.CustomerDao;
import com.bankapp.dao.Database;
import com.bankapp.model.Customer;
import com.bankapp.model.CustomerSummary;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC implementation of {@link CustomerDao}.
 *
 * Every query uses a PreparedStatement with ? placeholders instead of
 * string concatenation — the driver sends values separately from the SQL,
 * which prevents SQL injection and handles quoting/escaping correctly.
 */
public class JdbcCustomerDao implements CustomerDao {

    @Override
    public Customer create(Customer customer) throws SQLException {
        String sql = "INSERT INTO customers (first_name, last_name, email) VALUES (?, ?, ?)";
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, customer.getFirstName());
            stmt.setString(2, customer.getLastName());
            stmt.setString(3, customer.getEmail());
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    customer.setId(keys.getInt(1));
                }
            }
            return customer;
        }
    }

    @Override
    public List<Customer> findAll() throws SQLException {
        String sql = "SELECT id, first_name, last_name, email FROM customers ORDER BY id";
        List<Customer> customers = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            // while loop: advance the cursor until the result set is exhausted.
            while (rs.next()) {
                customers.add(mapRow(rs));
            }
        }
        return customers;
    }

    @Override
    public Customer findById(int id) throws SQLException {
        String sql = "SELECT id, first_name, last_name, email FROM customers WHERE id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    @Override
    public boolean update(Customer customer) throws SQLException {
        String sql = "UPDATE customers SET first_name = ?, last_name = ?, email = ? WHERE id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, customer.getFirstName());
            stmt.setString(2, customer.getLastName());
            stmt.setString(3, customer.getEmail());
            stmt.setInt(4, customer.getId());
            return stmt.executeUpdate() == 1;
        }
    }

    @Override
    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM customers WHERE id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() == 1;
        }
    }

    /**
     * LEFT JOIN keeps every customer even if they have no accounts —
     * their account_count is simply 0. An INNER JOIN would drop them.
     * GROUP BY collapses the joined rows back to one row per customer so
     * COUNT and SUM aggregate per customer.
     */
    @Override
    public List<CustomerSummary> findSummaries() throws SQLException {
        String sql = """
                SELECT c.id,
                       c.first_name || ' ' || c.last_name AS full_name,
                       c.email,
                       COUNT(a.id)                        AS account_count,
                       COALESCE(SUM(a.balance), 0)        AS total_balance
                FROM customers c
                LEFT JOIN accounts a ON a.customer_id = c.id
                GROUP BY c.id, c.first_name, c.last_name, c.email
                ORDER BY c.id
                """;
        List<CustomerSummary> summaries = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                summaries.add(new CustomerSummary(
                        rs.getInt("id"),
                        rs.getString("full_name"),
                        rs.getString("email"),
                        rs.getInt("account_count"),
                        rs.getDouble("total_balance")));
            }
        }
        return summaries;
    }

    /** Translates the current ResultSet row into a Customer object. */
    private Customer mapRow(ResultSet rs) throws SQLException {
        return new Customer(
                rs.getInt("id"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("email"));
    }
}

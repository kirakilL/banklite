package com.bankapp.dao;

import com.bankapp.model.Customer;
import com.bankapp.model.CustomerSummary;

import java.sql.SQLException;
import java.util.List;

/**
 * DAO (Data Access Object) contract for customers.
 *
 * The service layer depends on this INTERFACE, never on the JDBC class
 * that implements it. That is abstraction through interfaces: the
 * persistence technology could be swapped (PostgreSQL, an in-memory fake
 * for tests, a REST client) without changing a line of business logic.
 */
public interface CustomerDao {

    /** CREATE — inserts the customer and fills in the generated id. */
    Customer create(Customer customer) throws SQLException;

    /** READ — all customers. */
    List<Customer> findAll() throws SQLException;

    /** READ — one customer, or null when the id does not exist. */
    Customer findById(int id) throws SQLException;

    /** UPDATE — rewrites the customer's editable fields. */
    boolean update(Customer customer) throws SQLException;

    /** DELETE — removes the customer; fails if accounts still reference it. */
    boolean delete(int id) throws SQLException;

    /** Aggregate view: LEFT JOIN + GROUP BY, one row per customer. */
    List<CustomerSummary> findSummaries() throws SQLException;
}

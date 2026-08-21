package com.bankapp.service;

import com.bankapp.dao.AccountDao;
import com.bankapp.dao.CustomerDao;
import com.bankapp.dao.Database;
import com.bankapp.dao.TransactionDao;
import com.bankapp.exception.AccountNotFoundException;
import com.bankapp.exception.CustomerNotFoundException;
import com.bankapp.exception.InsufficientFundsException;
import com.bankapp.exception.InvalidAmountException;
import com.bankapp.model.Account;
import com.bankapp.model.CheckingAccount;
import com.bankapp.model.Customer;
import com.bankapp.model.CustomerSummary;
import com.bankapp.model.InterestBearing;
import com.bankapp.model.SavingsAccount;
import com.bankapp.model.Transaction;
import com.bankapp.model.TransactionType;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * The business-logic layer. It enforces the bank's rules, coordinates
 * the DAOs, and knows nothing about HTTP or SQL details.
 *
 * Note the field types: the service depends on the DAO INTERFACES
 * (CustomerDao, AccountDao, TransactionDao) and receives concrete
 * implementations through the constructor — "program to an interface,
 * not an implementation."
 */
public class BankService {

    /** How many entries the in-memory activity feed keeps. */
    private static final int ACTIVITY_LIMIT = 10;

    private static final Random RANDOM = new Random();
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final CustomerDao customerDao;
    private final AccountDao accountDao;
    private final TransactionDao transactionDao;

    /**
     * Deque used as a bounded queue: new entries are added at the head
     * and the oldest fall off the tail. This is deliberately in-memory
     * session state (not persisted), unlike the transactions table.
     */
    private final Deque<String> recentActivity = new ArrayDeque<>();

    public BankService(CustomerDao customerDao, AccountDao accountDao,
                       TransactionDao transactionDao) {
        this.customerDao = customerDao;
        this.accountDao = accountDao;
        this.transactionDao = transactionDao;
    }

    // ---- Customers ----------------------------------------------------

    public List<Customer> listCustomers() throws SQLException {
        return customerDao.findAll();
    }

    public List<CustomerSummary> customerSummaries() throws SQLException {
        return customerDao.findSummaries();
    }

    public Customer createCustomer(String firstName, String lastName, String email)
            throws SQLException {
        Customer customer = new Customer(firstName, lastName, email);

        // Enhanced for loop: readable iteration over the whole collection.
        for (Customer existing : customerDao.findAll()) {
            if (existing.getEmail().equalsIgnoreCase(customer.getEmail())) {
                throw new IllegalArgumentException(
                        "A customer with email " + customer.getEmail() + " already exists.");
            }
        }

        Customer created = customerDao.create(customer);
        logActivity("New customer registered: " + created.getFullName());
        return created;
    }

    // ---- Accounts -----------------------------------------------------

    public List<Account> listAccounts() throws SQLException {
        return accountDao.findAll();
    }

    /** Null-checks the DAO result and converts "no row" into a checked exception. */
    public Account getAccount(int accountId) throws SQLException, AccountNotFoundException {
        Account account = accountDao.findById(accountId);
        if (account == null) {
            throw new AccountNotFoundException(accountId);
        }
        return account;
    }

    /**
     * Opens a new account for an existing customer.
     * The switch statement picks the concrete class to instantiate; from
     * here on the rest of the system only sees the abstract type Account.
     */
    public Account openAccount(int customerId, String accountType, double openingDeposit)
            throws SQLException, CustomerNotFoundException {
        Customer owner = customerDao.findById(customerId);
        if (owner == null) {
            throw new CustomerNotFoundException(customerId);
        }
        if (openingDeposit < 0) {
            throw new InvalidAmountException(openingDeposit);
        }

        String type = accountType == null ? "" : accountType.trim().toUpperCase();
        String accountNumber = generateAccountNumber(type);

        Account account;
        switch (type) {
            case "CHECKING":
                account = new CheckingAccount(accountNumber, customerId, openingDeposit);
                break;
            case "SAVINGS":
                account = new SavingsAccount(accountNumber, customerId, openingDeposit);
                break;
            default:
                throw new IllegalArgumentException(
                        "Unknown account type '" + accountType + "'. Use CHECKING or SAVINGS.");
        }

        Account created = accountDao.create(account);
        if (openingDeposit > 0) {
            transactionDao.record(new Transaction(created.getId(), TransactionType.DEPOSIT,
                    openingDeposit, created.getBalance(), "Opening deposit"));
        }
        created.setOwnerName(owner.getFullName());
        logActivity("Opened " + type + " account " + accountNumber
                + " for " + owner.getFullName());
        return created;
    }

    /**
     * Generates a unique account number.
     * A HashSet gives O(1) duplicate checks, and the do-while loop always
     * produces at least one candidate before testing it.
     */
    private String generateAccountNumber(String type) throws SQLException {
        Set<String> existingNumbers = new HashSet<>();
        for (Account account : accountDao.findAll()) {
            existingNumbers.add(account.getAccountNumber());
        }

        String prefix = "SAVINGS".equals(type) ? "SAV-" : "CHK-"; // ternary operator
        String candidate;
        do {
            candidate = prefix + (10000000 + RANDOM.nextInt(90000000));
        } while (existingNumbers.contains(candidate));
        return candidate;
    }

    // ---- Money movement ----------------------------------------------

    /** Deposits into an account and records the ledger entry. */
    public Account deposit(int accountId, double amount)
            throws SQLException, AccountNotFoundException {
        Account account = getAccount(accountId);
        account.deposit(amount); // shared behavior from the abstract class
        accountDao.updateBalance(accountId, account.getBalance());
        transactionDao.record(new Transaction(accountId, TransactionType.DEPOSIT,
                amount, account.getBalance(), "Deposit"));
        logActivity(String.format("Deposited $%.2f into %s", amount, account.getAccountNumber()));
        return account;
    }

    /**
     * Withdraws from an account. account.withdraw(...) is the polymorphic
     * call: at runtime the JVM runs CheckingAccount's or SavingsAccount's
     * version depending on the row that was loaded.
     */
    public Account withdraw(int accountId, double amount)
            throws SQLException, AccountNotFoundException, InsufficientFundsException {
        Account account = getAccount(accountId);
        account.withdraw(amount);
        accountDao.updateBalance(accountId, account.getBalance());
        transactionDao.record(new Transaction(accountId, TransactionType.WITHDRAWAL,
                amount, account.getBalance(), "Withdrawal"));
        logActivity(String.format("Withdrew $%.2f from %s", amount, account.getAccountNumber()));
        return account;
    }

    /**
     * Transfers money between two accounts ATOMICALLY.
     *
     * This is TCL (Transaction Control Language) from the JDBC side:
     * setAutoCommit(false) opens a transaction, commit() makes all four
     * writes permanent together, and rollback() in the catch block undoes
     * everything if any step fails — the database can never be left with
     * money subtracted from one account but not added to the other.
     */
    public Map<String, Object> transfer(int fromAccountId, int toAccountId, double amount)
            throws SQLException, AccountNotFoundException, InsufficientFundsException {
        if (fromAccountId == toAccountId) {
            throw new IllegalArgumentException("Cannot transfer an account to itself.");
        }

        Account from = getAccount(fromAccountId);
        Account to = getAccount(toAccountId);

        // Apply the business rules in memory first (may throw).
        from.withdraw(amount);
        to.deposit(amount);

        Connection conn = Database.getConnection();
        try {
            conn.setAutoCommit(false); // BEGIN TRANSACTION

            accountDao.updateBalance(conn, fromAccountId, from.getBalance());
            accountDao.updateBalance(conn, toAccountId, to.getBalance());
            transactionDao.record(conn, new Transaction(fromAccountId, TransactionType.TRANSFER_OUT,
                    amount, from.getBalance(), "Transfer to " + to.getAccountNumber(), toAccountId));
            transactionDao.record(conn, new Transaction(toAccountId, TransactionType.TRANSFER_IN,
                    amount, to.getBalance(), "Transfer from " + from.getAccountNumber(), fromAccountId));

            conn.commit();   // COMMIT: all four writes become permanent
        } catch (SQLException e) {
            conn.rollback(); // ROLLBACK: undo every write in this transaction
            throw e;
        } finally {
            // finally always runs — success or failure — so the
            // connection is never leaked.
            conn.setAutoCommit(true);
            conn.close();
        }

        logActivity(String.format("Transferred $%.2f from %s to %s",
                amount, from.getAccountNumber(), to.getAccountNumber()));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fromAccount", from.getAccountNumber());
        result.put("toAccount", to.getAccountNumber());
        result.put("amount", amount);
        result.put("fromBalance", from.getBalance());
        result.put("toBalance", to.getBalance());
        return result;
    }

    /**
     * Credits one month of interest to every account that supports it.
     * instanceof + the InterestBearing interface let this method work on
     * a mixed List&lt;Account&gt; without knowing any concrete classes.
     */
    public Map<String, Object> applyMonthlyInterestToAll()
            throws SQLException {
        int accountsCredited = 0;
        double totalInterest = 0;

        for (Account account : accountDao.findAll()) {
            if (account instanceof InterestBearing) {
                InterestBearing earning = (InterestBearing) account;
                double credited = earning.applyMonthlyInterest();
                if (credited > 0) {
                    accountDao.updateBalance(account.getId(), account.getBalance());
                    transactionDao.record(new Transaction(account.getId(), TransactionType.INTEREST,
                            credited, account.getBalance(), "Monthly interest"));
                    accountsCredited++;
                    totalInterest += credited;
                }
            }
        }

        logActivity(String.format("Applied monthly interest: $%.2f across %d account(s)",
                totalInterest, accountsCredited));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("accountsCredited", accountsCredited);
        result.put("totalInterest", Math.round(totalInterest * 100.0) / 100.0);
        return result;
    }

    // ---- Transactions & reporting ------------------------------------

    /** History for one account, sorted in Java via Comparable (newest first). */
    public List<Transaction> getTransactionsForAccount(int accountId)
            throws SQLException, AccountNotFoundException {
        getAccount(accountId); // 404 if the account does not exist
        List<Transaction> history = transactionDao.findByAccountId(accountId);
        Collections.sort(history); // uses Transaction.compareTo(...)
        return history;
    }

    public List<Transaction> recentTransactions(int limit) throws SQLException {
        return transactionDao.findRecent(limit);
    }

    /**
     * Bank-wide stats assembled with a Map. totalsByType is built by
     * iterating the accounts once and accumulating per account type.
     */
    public Map<String, Object> stats() throws SQLException {
        List<Account> accounts = accountDao.findAll();

        Map<String, Double> totalsByType = new HashMap<>();
        double bankTotal = 0;
        for (Account account : accounts) {
            String key = account.getAccountType();
            double current = totalsByType.getOrDefault(key, 0.0);
            totalsByType.put(key, Math.round((current + account.getBalance()) * 100.0) / 100.0);
            bankTotal += account.getBalance();
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("customerCount", customerDao.findAll().size());
        stats.put("accountCount", accounts.size());
        stats.put("bankTotal", Math.round(bankTotal * 100.0) / 100.0);
        stats.put("totalsByType", totalsByType);
        return stats;
    }

    // ---- In-memory activity feed -------------------------------------

    /** synchronized: the HTTP server handles requests on multiple threads. */
    private synchronized void logActivity(String message) {
        recentActivity.addFirst("[" + LocalTime.now().format(TIME_FORMAT) + "] " + message);
        while (recentActivity.size() > ACTIVITY_LIMIT) {
            recentActivity.removeLast();
        }
    }

    /** Defensive copy: callers can read the feed but never mutate it. */
    public synchronized List<String> getRecentActivity() {
        return new ArrayList<>(recentActivity);
    }
}

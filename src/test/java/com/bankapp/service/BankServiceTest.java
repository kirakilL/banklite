package com.bankapp.service;

import com.bankapp.dao.Database;
import com.bankapp.dao.jdbc.JdbcAccountDao;
import com.bankapp.dao.jdbc.JdbcCustomerDao;
import com.bankapp.dao.jdbc.JdbcTransactionDao;
import com.bankapp.exception.AccountNotFoundException;
import com.bankapp.exception.InsufficientFundsException;
import com.bankapp.model.Account;
import com.bankapp.model.Transaction;
import com.bankapp.model.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests: the real service + real DAOs against a throwaway
 * SQLite database file created fresh for every test (@TempDir), so tests
 * never touch the application's bank.db and never depend on each other.
 */
class BankServiceTest {

    @TempDir
    Path tempDir;

    private BankService service;

    @BeforeEach
    void setUp() throws Exception {
        Database.useDatabase("jdbc:sqlite:" + tempDir.resolve("test.db"));
        Database.initialize(); // schema + seed data
        service = new BankService(new JdbcCustomerDao(), new JdbcAccountDao(),
                new JdbcTransactionDao());
    }

    @Test
    void openAccountPersistsAndRecordsOpeningDeposit() throws Exception {
        Account opened = service.openAccount(1, "CHECKING", 200.00);

        assertTrue(opened.getId() > 0, "database id should be generated");
        assertEquals("CHECKING", opened.getAccountType());
        assertEquals(200.00, opened.getBalance(), 0.001);

        List<Transaction> history = service.getTransactionsForAccount(opened.getId());
        assertEquals(1, history.size());
        assertEquals(TransactionType.DEPOSIT, history.get(0).getType());
    }

    @Test
    void depositPersistsNewBalance() throws Exception {
        Account account = service.openAccount(1, "SAVINGS", 100.00);
        service.deposit(account.getId(), 50.00);

        Account reloaded = service.getAccount(account.getId());
        assertEquals(150.00, reloaded.getBalance(), 0.001);
    }

    @Test
    void failedWithdrawalChangesNothingInTheDatabase() throws Exception {
        Account account = service.openAccount(1, "SAVINGS", 100.00);

        assertThrows(InsufficientFundsException.class,
                () -> service.withdraw(account.getId(), 90.00)); // breaks $25 minimum

        Account reloaded = service.getAccount(account.getId());
        assertEquals(100.00, reloaded.getBalance(), 0.001);
        assertEquals(1, service.getTransactionsForAccount(account.getId()).size(),
                "only the opening deposit should be recorded");
    }

    @Test
    void transferMovesMoneyAtomicallyAndRecordsBothLegs() throws Exception {
        Account from = service.openAccount(1, "CHECKING", 500.00);
        Account to = service.openAccount(2, "CHECKING", 100.00);

        Map<String, Object> result = service.transfer(from.getId(), to.getId(), 200.00);

        assertEquals(300.00, service.getAccount(from.getId()).getBalance(), 0.001);
        assertEquals(300.00, service.getAccount(to.getId()).getBalance(), 0.001);
        assertNotNull(result.get("fromBalance"));

        List<Transaction> fromHistory = service.getTransactionsForAccount(from.getId());
        assertEquals(TransactionType.TRANSFER_OUT, fromHistory.get(0).getType());
        List<Transaction> toHistory = service.getTransactionsForAccount(to.getId());
        assertEquals(TransactionType.TRANSFER_IN, toHistory.get(0).getType());
    }

    @Test
    void transferToSameAccountIsRejected() throws Exception {
        Account account = service.openAccount(1, "CHECKING", 500.00);
        assertThrows(IllegalArgumentException.class,
                () -> service.transfer(account.getId(), account.getId(), 50.00));
    }

    @Test
    void unknownAccountIdRaisesNotFound() {
        assertThrows(AccountNotFoundException.class, () -> service.getAccount(99999));
    }

    @Test
    void interestIsCreditedOnlyToSavingsAccounts() throws Exception {
        // Seed data contains 2 savings + 2 checking accounts.
        Map<String, Object> result = service.applyMonthlyInterestToAll();
        assertEquals(2, result.get("accountsCredited"));

        // SAV-10000002: 5000 * 0.045 / 12 = 18.75
        Account savings = service.getAccount(2);
        assertEquals(5018.75, savings.getBalance(), 0.001);

        // Checking accounts untouched:
        assertEquals(1250.00, service.getAccount(1).getBalance(), 0.001);
    }

    @Test
    void duplicateCustomerEmailIsRejected() throws Exception {
        assertThrows(IllegalArgumentException.class,
                () -> service.createCustomer("Another", "Alice", "alice.johnson@example.com"));
    }

    @Test
    void transactionHistoryIsSortedNewestFirst() throws Exception {
        Account account = service.openAccount(1, "CHECKING", 100.00);
        service.deposit(account.getId(), 10.00);
        service.deposit(account.getId(), 20.00);

        List<Transaction> history = service.getTransactionsForAccount(account.getId());
        assertEquals(3, history.size());
        // Comparable ordering: newest (highest id) first.
        assertTrue(history.get(0).getId() > history.get(1).getId());
        assertTrue(history.get(1).getId() > history.get(2).getId());
    }
}

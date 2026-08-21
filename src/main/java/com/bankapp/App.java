package com.bankapp;

import com.bankapp.dao.AccountDao;
import com.bankapp.dao.CustomerDao;
import com.bankapp.dao.Database;
import com.bankapp.dao.TransactionDao;
import com.bankapp.dao.jdbc.JdbcAccountDao;
import com.bankapp.dao.jdbc.JdbcCustomerDao;
import com.bankapp.dao.jdbc.JdbcTransactionDao;
import com.bankapp.service.BankService;
import com.bankapp.web.ApiServer;

/**
 * Application entry point.
 *
 * Wires the layers together by hand (constructor injection):
 *
 *   web (ApiServer)  ->  service (BankService)  ->  dao (interfaces)  ->  SQLite
 *
 * Each layer only knows about the one directly beneath it, and the
 * service layer sees DAO interfaces rather than JDBC classes.
 */
public class App {

    public static void main(String[] args) throws Exception {
        // 1. Create tables + seed data on first run.
        Database.initialize();

        // 2. Wire dependencies: interfaces on the left, implementations on the right.
        CustomerDao customerDao = new JdbcCustomerDao();
        AccountDao accountDao = new JdbcAccountDao();
        TransactionDao transactionDao = new JdbcTransactionDao();
        BankService service = new BankService(customerDao, accountDao, transactionDao);

        // 3. Start the web server (PORT env var overrides the default 8080).
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        ApiServer server = new ApiServer(service, port);
        server.start();

        System.out.println("==========================================");
        System.out.println("  BankLite is running");
        System.out.println("  Web UI : http://localhost:" + port);
        System.out.println("  API    : http://localhost:" + port + "/api/accounts");
        System.out.println("  Stop   : Ctrl+C");
        System.out.println("==========================================");
    }
}

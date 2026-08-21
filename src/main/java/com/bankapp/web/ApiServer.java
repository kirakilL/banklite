package com.bankapp.web;

import com.bankapp.exception.AccountNotFoundException;
import com.bankapp.exception.CustomerNotFoundException;
import com.bankapp.exception.InsufficientFundsException;
import com.bankapp.exception.InvalidAmountException;
import com.bankapp.model.Account;
import com.bankapp.model.Customer;
import com.bankapp.service.BankService;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * A small REST API + static file server built on the JDK's built-in
 * com.sun.net.httpserver.HttpServer — no web framework, so every step
 * (routing, JSON, status codes) is explicit and easy to follow.
 *
 * Error handling strategy: the service and model layers throw meaningful
 * exceptions; this layer catches each family and translates it to the
 * matching HTTP status code (400 / 404 / 409 / 500).
 */
public class ApiServer {

    private static final Gson GSON = new Gson();

    private final BankService service;
    private final int port;
    private HttpServer server;

    public ApiServer(BankService service, int port) {
        this.service = service;
        this.port = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api", this::handleApi);
        server.createContext("/", this::handleStatic);
        // A small thread pool: the server handles requests concurrently.
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    // ---- API dispatch -------------------------------------------------

    private void handleApi(HttpExchange exchange) throws IOException {
        try {
            route(exchange);
        } catch (InvalidAmountException | IllegalArgumentException e) {
            // Bad input from the client -> 400 Bad Request.
            sendJson(exchange, 400, errorJson(e.getMessage()));
        } catch (AccountNotFoundException | CustomerNotFoundException e) {
            // Multi-catch: two sibling exception types, one handler -> 404.
            sendJson(exchange, 404, errorJson(e.getMessage()));
        } catch (InsufficientFundsException e) {
            // Understood, but business rules refuse it -> 409 Conflict.
            sendJson(exchange, 409, errorJson(e.getMessage()));
        } catch (SQLException e) {
            e.printStackTrace();
            sendJson(exchange, 500, errorJson("A database error occurred."));
        } catch (Exception e) {
            e.printStackTrace();
            sendJson(exchange, 500, errorJson("Unexpected server error."));
        }
    }

    private void route(HttpExchange exchange) throws Exception {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        // "/api/accounts/3/deposit" -> ["", "api", "accounts", "3", "deposit"]
        String[] parts = path.split("/");
        String resource = parts.length > 2 ? parts[2] : "";

        // switch statement dispatching on the resource segment.
        switch (resource) {
            case "customers":
                handleCustomers(exchange, method, parts);
                break;
            case "accounts":
                handleAccounts(exchange, method, parts);
                break;
            case "transfer":
                handleTransfer(exchange, method);
                break;
            case "transactions":
                handleTransactions(exchange, method, parts);
                break;
            case "interest":
                handleInterest(exchange, method);
                break;
            case "stats":
                requireMethod(method, "GET");
                sendJson(exchange, 200, GSON.toJsonTree(service.stats()));
                break;
            case "activity":
                requireMethod(method, "GET");
                sendJson(exchange, 200, GSON.toJsonTree(service.getRecentActivity()));
                break;
            default:
                sendJson(exchange, 404, errorJson("Unknown API endpoint: " + path));
        }
    }

    // ---- Endpoint handlers -------------------------------------------

    /**
     * GET  /api/customers          -> list with account counts (LEFT JOIN)
     * POST /api/customers          -> create a customer
     */
    private void handleCustomers(HttpExchange exchange, String method, String[] parts)
            throws Exception {
        if (parts.length == 3 && method.equals("GET")) {
            sendJson(exchange, 200, GSON.toJsonTree(service.customerSummaries()));
        } else if (parts.length == 3 && method.equals("POST")) {
            JsonObject body = parseBody(exchange);
            Customer created = service.createCustomer(
                    requireString(body, "firstName"),
                    requireString(body, "lastName"),
                    requireString(body, "email"));
            sendJson(exchange, 201, GSON.toJsonTree(created));
        } else {
            sendJson(exchange, 405, errorJson("Method not allowed."));
        }
    }

    /**
     * GET  /api/accounts                    -> all accounts
     * POST /api/accounts                    -> open an account
     * GET  /api/accounts/{id}/transactions  -> one account's history
     * POST /api/accounts/{id}/deposit       -> deposit money
     * POST /api/accounts/{id}/withdraw      -> withdraw money
     */
    private void handleAccounts(HttpExchange exchange, String method, String[] parts)
            throws Exception {
        if (parts.length == 3) {
            if (method.equals("GET")) {
                sendJson(exchange, 200, accountsToJson(service.listAccounts()));
            } else if (method.equals("POST")) {
                JsonObject body = parseBody(exchange);
                Account opened = service.openAccount(
                        requireInt(body, "customerId"),
                        requireString(body, "accountType"),
                        body.has("openingDeposit") ? requireDouble(body, "openingDeposit") : 0.0);
                sendJson(exchange, 201, accountToJson(opened));
            } else {
                sendJson(exchange, 405, errorJson("Method not allowed."));
            }
            return;
        }

        if (parts.length == 5) {
            int accountId = parseId(parts[3]);
            String action = parts[4];

            if (method.equals("GET") && action.equals("transactions")) {
                sendJson(exchange, 200, GSON.toJsonTree(service.getTransactionsForAccount(accountId)));
            } else if (method.equals("POST") && action.equals("deposit")) {
                JsonObject body = parseBody(exchange);
                Account account = service.deposit(accountId, requireDouble(body, "amount"));
                sendJson(exchange, 200, accountToJson(account));
            } else if (method.equals("POST") && action.equals("withdraw")) {
                JsonObject body = parseBody(exchange);
                Account account = service.withdraw(accountId, requireDouble(body, "amount"));
                sendJson(exchange, 200, accountToJson(account));
            } else {
                sendJson(exchange, 404, errorJson("Unknown account action: " + action));
            }
            return;
        }

        sendJson(exchange, 404, errorJson("Unknown accounts endpoint."));
    }

    /** POST /api/transfer  {fromAccountId, toAccountId, amount} */
    private void handleTransfer(HttpExchange exchange, String method) throws Exception {
        requireMethod(method, "POST");
        JsonObject body = parseBody(exchange);
        sendJson(exchange, 200, GSON.toJsonTree(service.transfer(
                requireInt(body, "fromAccountId"),
                requireInt(body, "toAccountId"),
                requireDouble(body, "amount"))));
    }

    /** GET /api/transactions/recent — latest ledger entries, bank-wide. */
    private void handleTransactions(HttpExchange exchange, String method, String[] parts)
            throws Exception {
        requireMethod(method, "GET");
        if (parts.length == 4 && parts[3].equals("recent")) {
            sendJson(exchange, 200, GSON.toJsonTree(service.recentTransactions(15)));
        } else {
            sendJson(exchange, 404, errorJson("Unknown transactions endpoint."));
        }
    }

    /** POST /api/interest — credit monthly interest to all savings accounts. */
    private void handleInterest(HttpExchange exchange, String method) throws Exception {
        requireMethod(method, "POST");
        sendJson(exchange, 200, GSON.toJsonTree(service.applyMonthlyInterestToAll()));
    }

    // ---- JSON helpers -------------------------------------------------

    /**
     * Accounts serialize through this helper so the JSON includes
     * accountType — produced by the polymorphic getAccountType() call on
     * whichever subclass the object really is.
     */
    private JsonObject accountToJson(Account account) {
        JsonObject json = GSON.toJsonTree(account).getAsJsonObject();
        json.addProperty("accountType", account.getAccountType());
        return json;
    }

    private JsonArray accountsToJson(List<Account> accounts) {
        JsonArray array = new JsonArray();
        for (Account account : accounts) {
            array.add(accountToJson(account));
        }
        return array;
    }

    private JsonObject errorJson(String message) {
        JsonObject json = new JsonObject();
        json.addProperty("error", message == null ? "Bad request." : message);
        return json;
    }

    private JsonObject parseBody(HttpExchange exchange) throws IOException {
        String raw = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (raw.isBlank()) {
            throw new IllegalArgumentException("Request body is required.");
        }
        try {
            return JsonParser.parseString(raw).getAsJsonObject();
        } catch (JsonSyntaxException | IllegalStateException e) {
            throw new IllegalArgumentException("Request body is not valid JSON.");
        }
    }

    private String requireString(JsonObject body, String field) {
        if (!body.has(field) || body.get(field).isJsonNull()) {
            throw new IllegalArgumentException("Field '" + field + "' is required.");
        }
        return body.get(field).getAsString();
    }

    private double requireDouble(JsonObject body, String field) {
        if (!body.has(field) || body.get(field).isJsonNull()) {
            throw new IllegalArgumentException("Field '" + field + "' is required.");
        }
        try {
            return body.get(field).getAsDouble();
        } catch (NumberFormatException | UnsupportedOperationException e) {
            throw new IllegalArgumentException("Field '" + field + "' must be a number.");
        }
    }

    private int requireInt(JsonObject body, String field) {
        if (!body.has(field) || body.get(field).isJsonNull()) {
            throw new IllegalArgumentException("Field '" + field + "' is required.");
        }
        try {
            return body.get(field).getAsInt();
        } catch (NumberFormatException | UnsupportedOperationException e) {
            throw new IllegalArgumentException("Field '" + field + "' must be an integer.");
        }
    }

    private int parseId(String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + raw + "' is not a valid numeric id.");
        }
    }

    private void requireMethod(String actual, String expected) {
        if (!expected.equals(actual)) {
            throw new IllegalArgumentException("Use HTTP " + expected + " for this endpoint.");
        }
    }

    private void sendJson(HttpExchange exchange, int status, Object bodyObject) throws IOException {
        byte[] bytes = GSON.toJson(bodyObject).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    // ---- Static files (the HTML/CSS/JS front end) ---------------------

    private void handleStatic(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.equals("/")) {
            path = "/index.html";
        }
        if (path.contains("..")) { // basic path-traversal guard
            sendText(exchange, 400, "Bad request");
            return;
        }

        InputStream in = ApiServer.class.getResourceAsStream("/public" + path);
        if (in == null) {
            sendText(exchange, 404, "Not found: " + path);
            return;
        }

        byte[] bytes;
        try (in) {
            bytes = in.readAllBytes();
        }
        exchange.getResponseHeaders().set("Content-Type", contentType(path));
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    /** Maps a file extension to its MIME type. */
    private String contentType(String path) {
        int dot = path.lastIndexOf('.');
        String extension = dot >= 0 ? path.substring(dot + 1).toLowerCase() : "";
        switch (extension) {
            case "html":
                return "text/html; charset=utf-8";
            case "css":
                return "text/css; charset=utf-8";
            case "js":
                return "application/javascript; charset=utf-8";
            case "svg":
                return "image/svg+xml";
            case "png":
                return "image/png";
            default:
                return "application/octet-stream";
        }
    }

    private void sendText(HttpExchange exchange, int status, String message) throws IOException {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}

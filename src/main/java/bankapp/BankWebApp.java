package bankapp;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

/**
 * Local web interface for the original terminal bank application.
 *
 * It deliberately uses only the JDK: no Maven, Gradle, Tomcat or external
 * dependency is required. The server binds to 127.0.0.1 by default, so it is
 * reachable from this computer only.
 */
public class BankWebApp {
    private static final String SESSION_COOKIE = "BANK_SESSION";
    private static final Path DATA_FILE = Path.of(
            System.getenv().getOrDefault("BANK_DATA_FILE", "bank_data.txt"));
    private static final String ADMIN_ID = env("BANK_ADMIN_ID", "admin");
    private static final String ADMIN_PASSWORD = env("BANK_ADMIN_PASSWORD", "admin");
    private static final String EMPLOYEE_ID = env("BANK_EMPLOYEE_ID", "employe");
    private static final String EMPLOYEE_PASSWORD = env("BANK_EMPLOYEE_PASSWORD", "employe");

    private final Object lock = new Object();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private BankSystem bank;

    private record Session(String role, String userId, LocalDateTime expiresAt) {
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(env("PORT", "8080"));
        BankWebApp app = new BankWebApp();
        app.bank = app.loadData();

        HttpServer server;
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        } catch (java.net.BindException e) {
            System.err.println("Le port " + port + " est déjà utilisé. Fermez l'autre serveur "
                    + "(par exemple Jenkins) ou lancez BankApp avec un autre PORT.");
            return;
        }
        server.createContext("/", app::handle);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        System.out.println("BankApp Web est disponible sur http://localhost:" + port);
        System.out.println("Comptes locaux de démonstration : admin/admin et employe/employe");
        System.out.println("Appuyez sur Ctrl+C pour arrêter le serveur.");
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();

            if ("GET".equals(method) && ("/".equals(path) || "/index.html".equals(path))) {
                sendResource(exchange, "/web/index.html", "text/html; charset=UTF-8");
            } else if ("GET".equals(method) && "/styles.css".equals(path)) {
                sendResource(exchange, "/web/styles.css", "text/css; charset=UTF-8");
            } else if ("GET".equals(method) && "/app.js".equals(path)) {
                sendResource(exchange, "/web/app.js", "text/javascript; charset=UTF-8");
            } else if ("POST".equals(method) && "/api/login".equals(path)) {
                login(exchange);
            } else if ("POST".equals(method) && "/api/logout".equals(path)) {
                logout(exchange);
            } else if ("GET".equals(method) && "/api/me".equals(path)) {
                me(exchange);
            } else if ("POST".equals(method) && "/api/action".equals(path)) {
                action(exchange);
            } else {
                sendJson(exchange, 404, errorJson("Page ou action introuvable."));
            }
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, errorJson(e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            sendJson(exchange, 500, errorJson("Erreur interne du serveur local."));
        }
    }

    private void login(HttpExchange exchange) throws IOException {
        Map<String, String> form = readForm(exchange);
        String role = required(form, "role").toLowerCase(Locale.ROOT);
        String userId = required(form, "userId").trim();
        String password = required(form, "password");

        boolean valid;
        synchronized (lock) {
            valid = switch (role) {
                case "admin" -> ADMIN_ID.equals(userId) && ADMIN_PASSWORD.equals(password);
                case "employee" -> EMPLOYEE_ID.equals(userId) && EMPLOYEE_PASSWORD.equals(password);
                case "customer" -> {
                    Customer customer = bank.getCustomer(userId);
                    yield customer != null && customer.login(password);
                }
                default -> false;
            };
        }

        if (!valid) {
            sendJson(exchange, 401, errorJson("Identifiants invalides."));
            return;
        }

        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        sessions.put(token, new Session(role, userId, LocalDateTime.now().plusHours(8)));

        Headers headers = exchange.getResponseHeaders();
        headers.add("Set-Cookie", SESSION_COOKIE + "=" + token
                + "; Path=/; HttpOnly; SameSite=Strict; Max-Age=28800");
        sendJson(exchange, 200, "{\"ok\":true,\"message\":\"Connexion réussie.\"}");
    }

    private void logout(HttpExchange exchange) throws IOException {
        String token = sessionToken(exchange);
        if (token != null) {
            sessions.remove(token);
        }
        exchange.getResponseHeaders().add("Set-Cookie",
                SESSION_COOKIE + "=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0");
        sendJson(exchange, 200, "{\"ok\":true,\"message\":\"Déconnexion réussie.\"}");
    }

    private void me(HttpExchange exchange) throws IOException {
        Session session = requireSession(exchange);
        if (session == null) {
            sendJson(exchange, 401, errorJson("Session expirée. Reconnectez-vous."));
            return;
        }

        synchronized (lock) {
            if ("customer".equals(session.role()) && bank.getCustomer(session.userId()) == null) {
                sessions.remove(sessionToken(exchange));
                sendJson(exchange, 401, errorJson("Ce compte client n'existe plus."));
                return;
            }
            sendJson(exchange, 200, dashboardJson(session));
        }
    }

    private void action(HttpExchange exchange) throws IOException {
        Session session = requireSession(exchange);
        if (session == null) {
            sendJson(exchange, 401, errorJson("Session expirée. Reconnectez-vous."));
            return;
        }

        Map<String, String> form = readForm(exchange);
        String action = required(form, "action");
        String message;

        synchronized (lock) {
            message = switch (session.role()) {
                case "employee" -> employeeAction(action, form);
                case "customer" -> customerAction(session.userId(), action, form);
                default -> throw new IllegalArgumentException(
                        "Le rôle administrateur est en lecture seule dans cette interface.");
            };
            saveData();
        }

        sendJson(exchange, 200,
                "{\"ok\":true,\"message\":\"" + json(message) + "\"}");
    }

    private String employeeAction(String action, Map<String, String> form) {
        return switch (action) {
            case "createCustomer" -> createCustomer(form);
            case "deposit" -> deposit(form);
            case "withdraw" -> withdraw(form);
            case "transfer" -> transfer(form);
            case "loan" -> grantLoan(form);
            case "closeCustomer" -> closeCustomer(form);
            case "processRequest" -> processRequest(form);
            default -> throw new IllegalArgumentException("Action employé inconnue.");
        };
    }

    private String createCustomer(Map<String, String> form) {
        String id = required(form, "customerId").trim();
        String password = required(form, "customerPassword");
        String accountNumber = required(form, "accountNumber").trim();

        if (bank.getCustomer(id) != null) {
            throw new IllegalArgumentException("Un client avec cet ID existe déjà.");
        }
        if (bank.findAccount(accountNumber) != null) {
            throw new IllegalArgumentException("Ce numéro de compte existe déjà.");
        }
        if (password.length() < 4) {
            throw new IllegalArgumentException("Le mot de passe client doit contenir au moins 4 caractères.");
        }

        bank.addCustomer(new Customer(id, password, accountNumber));
        return "Client " + id + " créé avec le compte " + accountNumber + ".";
    }

    private String deposit(Map<String, String> form) {
        Customer customer = customerByAccount(required(form, "accountNumber").trim());
        double amount = positiveAmount(form, "amount");
        ensureNotFrozen(customer);

        if (amount >= 10_000) {
            double fee = amount * 0.02;
            customer.depositToAccount(amount - fee);
            bank.addDepositProfit(fee, customer.getAccount().getAccountNumber());
            return String.format(Locale.FRANCE,
                    "Dépôt effectué : %.2f TND crédités, %.2f TND de frais.", amount - fee, fee);
        }

        customer.depositToAccount(amount);
        return String.format(Locale.FRANCE, "Dépôt de %.2f TND effectué.", amount);
    }

    private String withdraw(Map<String, String> form) {
        Customer customer = customerByAccount(required(form, "accountNumber").trim());
        double amount = positiveAmount(form, "amount");
        ensureNotFrozen(customer);

        if (!customer.getAccount().withdraw(amount)) {
            throw new IllegalArgumentException("Solde insuffisant.");
        }
        return String.format(Locale.FRANCE, "Retrait de %.2f TND effectué.", amount);
    }

    private String transfer(Map<String, String> form) {
        String from = required(form, "fromAccount").trim();
        String to = required(form, "toAccount").trim();
        double amount = positiveAmount(form, "amount");
        if (from.equals(to)) {
            throw new IllegalArgumentException("Le compte source et le compte destination doivent être différents.");
        }

        Customer source = customerByAccount(from);
        Customer destination = customerByAccount(to);
        ensureNotFrozen(source);

        if (!source.getAccount().transferWithFee(destination.getAccount(), amount, bank)) {
            throw new IllegalArgumentException("Solde insuffisant pour ce transfert.");
        }
        return String.format(Locale.FRANCE,
                "Transfert effectué. Frais de 1 %% inclus, %.2f TND reçus.", amount * 0.99);
    }

    private String grantLoan(Map<String, String> form) {
        Customer customer = customerByAccount(required(form, "accountNumber").trim());
        double amount = positiveAmount(form, "amount");

        if (!customer.canTakeLoan()) {
            throw new IllegalArgumentException(
                    "Prêt impossible : le client doit avoir déjà déposé, avoir un solde de 0 TND et aucun prêt en cours.");
        }

        double interest = amount * 0.05;
        customer.setLoanAmount(amount);
        customer.setRemainingLoan(amount);
        customer.setAccountFrozen(true);
        bank.addLoanProfit(interest, customer.getId());
        customer.addNotification("Prêt accordé : " + money(amount)
                + ". Intérêt prévu : " + money(interest) + ".");
        customer.addNotification("Votre compte est gelé jusqu'au remboursement total du prêt.");
        return "Prêt de " + money(amount) + " accordé. Le compte est gelé.";
    }

    private String closeCustomer(Map<String, String> form) {
        Customer customer = customerByAccount(required(form, "accountNumber").trim());
        ensureClosable(customer);
        bank.removeCustomer(customer.getId());
        bank.getRequests().removeIf(request -> request.getCustomer().getId().equals(customer.getId()));
        return "Compte " + customer.getAccount().getAccountNumber() + " fermé.";
    }

    private String processRequest(Map<String, String> form) {
        int index = parseIndex(required(form, "index"));
        boolean accept = "accept".equals(required(form, "decision"));
        List<Request> requests = bank.getRequests();
        if (index < 0 || index >= requests.size()) {
            throw new IllegalArgumentException("Cette demande n'existe plus. Actualisez la page.");
        }

        Request request = requests.get(index);
        Customer customer = request.getCustomer();

        if (!accept) {
            request.setStatus("Refusé");
            customer.addNotification("Votre demande a été refusée par l'employé.");
            bank.removeRequest(request);
            return "Demande refusée.";
        }

        if (request.getType() == Request.Type.FERMER_COMPTE) {
            ensureClosable(customer);
            bank.removeCustomer(customer.getId());
            bank.getRequests().removeIf(item -> item.getCustomer().getId().equals(customer.getId()));
            return "Demande acceptée : compte fermé.";
        }

        Customer destination = bank.findCustomerByAccount(request.getDestination());
        if (destination == null) {
            throw new IllegalArgumentException("Compte destination introuvable.");
        }
        ensureNotFrozen(customer);
        if (!customer.getAccount().transferWithFee(destination.getAccount(), request.getAmount(), bank)) {
            throw new IllegalArgumentException("Solde insuffisant pour accepter ce transfert.");
        }
        request.setStatus("Accepté");
        customer.addNotification("Votre transfert a été effectué avec succès.");
        bank.removeRequest(request);
        return "Demande acceptée : transfert effectué.";
    }

    private String customerAction(String customerId, String action, Map<String, String> form) {
        Customer customer = bank.getCustomer(customerId);
        if (customer == null) {
            throw new IllegalArgumentException("Compte client introuvable.");
        }

        return switch (action) {
            case "requestTransfer" -> requestTransfer(customer, form);
            case "requestClose" -> requestClose(customer);
            case "repayLoan" -> repayLoan(customer, form);
            case "changePassword" -> changePassword(customer, form);
            default -> throw new IllegalArgumentException("Action client inconnue.");
        };
    }

    private String requestTransfer(Customer customer, Map<String, String> form) {
        double amount = positiveAmount(form, "amount");
        String destination = required(form, "destination").trim();
        ensureNotFrozen(customer);
        if (customer.getRemainingLoan() > 0) {
            throw new IllegalArgumentException("Impossible : vous avez un prêt non remboursé.");
        }
        if (destination.equals(customer.getAccount().getAccountNumber())) {
            throw new IllegalArgumentException("Choisissez un autre compte destination.");
        }
        if (bank.findAccount(destination) == null) {
            throw new IllegalArgumentException("Compte destination introuvable.");
        }
        if (amount > customer.getAccount().getBalance()) {
            throw new IllegalArgumentException("Solde insuffisant.");
        }

        bank.addRequest(new Request(Request.Type.TRANSFERT, customer, amount, destination));
        return "Demande de transfert envoyée à l'employé.";
    }

    private String requestClose(Customer customer) {
        ensureClosable(customer);
        bank.addRequest(new Request(Request.Type.FERMER_COMPTE, customer));
        return "Demande de fermeture envoyée à l'employé.";
    }

    private String repayLoan(Customer customer, Map<String, String> form) {
        double amount = positiveAmount(form, "amount");
        if (customer.getRemainingLoan() <= 0) {
            throw new IllegalArgumentException("Aucun prêt à rembourser.");
        }
        customer.repayLoan(amount);
        return customer.getRemainingLoan() <= 0
                ? "Prêt remboursé. Votre compte est débloqué."
                : "Remboursement enregistré. Reste : " + money(customer.getRemainingLoan()) + ".";
    }

    private String changePassword(Customer customer, Map<String, String> form) {
        String oldPassword = required(form, "oldPassword");
        String newPassword = required(form, "newPassword");
        if (newPassword.length() < 4) {
            throw new IllegalArgumentException("Le nouveau mot de passe doit contenir au moins 4 caractères.");
        }
        if (!customer.changePassword(oldPassword, newPassword)) {
            throw new IllegalArgumentException("Ancien mot de passe incorrect.");
        }
        return "Mot de passe changé avec succès.";
    }

    private Customer customerByAccount(String accountNumber) {
        Customer customer = bank.findCustomerByAccount(accountNumber);
        if (customer == null) {
            throw new IllegalArgumentException("Compte introuvable : " + accountNumber);
        }
        return customer;
    }

    private void ensureNotFrozen(Customer customer) {
        if (customer.isAccountFrozen()) {
            throw new IllegalArgumentException("Compte gelé : remboursez le prêt pour le débloquer.");
        }
    }

    private void ensureClosable(Customer customer) {
        if (customer.getAccount().getBalance() != 0) {
            throw new IllegalArgumentException("Fermeture impossible : le solde doit être égal à 0 TND.");
        }
        if (customer.getRemainingLoan() > 0) {
            throw new IllegalArgumentException("Fermeture impossible : prêt non remboursé.");
        }
    }

    private String dashboardJson(Session session) {
        StringBuilder out = new StringBuilder();
        out.append("{\"ok\":true");
        out.append(",\"role\":\"").append(json(session.role())).append('"');
        out.append(",\"userId\":\"").append(json(session.userId())).append('"');
        out.append(",\"stats\":").append(statsJson());
        out.append(",\"customers\":").append(customersJson(session));
        out.append(",\"requests\":").append(requestsJson(session));
        out.append(",\"profits\":").append(profitsJson(session));
        out.append('}');
        return out.toString();
    }

    private String statsJson() {
        double totalBalance = bank.getAllCustomers().stream()
                .mapToDouble(customer -> customer.getAccount().getBalance()).sum();
        double totalLoans = bank.getAllCustomers().stream()
                .mapToDouble(Customer::getRemainingLoan).sum();
        return "{"
                + "\"customers\":" + bank.getAllCustomers().size()
                + ",\"requests\":" + bank.getRequests().size()
                + ",\"totalBalance\":" + number(totalBalance)
                + ",\"totalLoans\":" + number(totalLoans)
                + ",\"totalProfits\":" + number(bank.getBankProfit().getTotalProfits())
                + "}";
    }

    private String customersJson(Session session) {
        List<Customer> customers = new ArrayList<>(bank.getAllCustomers());
        customers.sort(Comparator.comparing(Customer::getId, String.CASE_INSENSITIVE_ORDER));
        if ("customer".equals(session.role())) {
            customers.removeIf(customer -> !customer.getId().equals(session.userId()));
        }

        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < customers.size(); i++) {
            Customer customer = customers.get(i);
            if (i > 0) out.append(',');
            out.append('{')
                    .append("\"id\":\"").append(json(customer.getId())).append("\",")
                    .append("\"accountNumber\":\"")
                    .append(json(customer.getAccount().getAccountNumber())).append("\",")
                    .append("\"balance\":").append(number(customer.getAccount().getBalance())).append(',')
                    .append("\"remainingLoan\":").append(number(customer.getRemainingLoan())).append(',')
                    .append("\"frozen\":").append(customer.isAccountFrozen()).append(',')
                    .append("\"notifications\":").append(stringArrayJson(customer.getNotifications())).append(',')
                    .append("\"history\":").append(historyJson(customer))
                    .append('}');
        }
        return out.append(']').toString();
    }

    private String historyJson(Customer customer) {
        List<Transaction> history = new ArrayList<>(customer.getAccount().getHistory());
        java.util.Collections.reverse(history);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < history.size(); i++) {
            Transaction transaction = history.get(i);
            if (i > 0) out.append(',');
            String date = transaction.getDate() == null ? ""
                    : formatter.format(transaction.getDate().toInstant()
                            .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime());
            out.append('{')
                    .append("\"date\":\"").append(json(date)).append("\",")
                    .append("\"type\":\"").append(json(transaction.getType())).append("\",")
                    .append("\"amount\":").append(number(transaction.getAmount()))
                    .append('}');
        }
        return out.append(']').toString();
    }

    private String requestsJson(Session session) {
        StringBuilder out = new StringBuilder("[");
        List<Request> requests = bank.getRequests();
        boolean first = true;
        for (int i = 0; i < requests.size(); i++) {
            Request request = requests.get(i);
            if ("customer".equals(session.role())
                    && !request.getCustomer().getId().equals(session.userId())) {
                continue;
            }
            if (!first) out.append(',');
            first = false;
            out.append('{')
                    .append("\"index\":").append(i).append(',')
                    .append("\"customerId\":\"").append(json(request.getCustomer().getId())).append("\",")
                    .append("\"type\":\"").append(json(request.getType().name())).append("\",")
                    .append("\"amount\":").append(number(request.getAmount())).append(',')
                    .append("\"destination\":\"")
                    .append(json(request.getDestination() == null ? "" : request.getDestination()))
                    .append("\",")
                    .append("\"status\":\"").append(json(request.getStatus())).append('"')
                    .append('}');
        }
        return out.append(']').toString();
    }

    private String profitsJson(Session session) {
        if ("customer".equals(session.role())) {
            return "null";
        }
        BankProfit profits = bank.getBankProfit();
        StringBuilder history = new StringBuilder("[");
        List<ProfitRecord> records = profits.getProfitHistory();
        for (int i = 0; i < records.size(); i++) {
            if (i > 0) history.append(',');
            history.append('"').append(json(records.get(i).toString())).append('"');
        }
        history.append(']');

        return "{"
                + "\"transfer\":" + number(profits.getTransferProfits())
                + ",\"loan\":" + number(profits.getLoanProfits())
                + ",\"deposit\":" + number(profits.getDepositProfits())
                + ",\"total\":" + number(profits.getTotalProfits())
                + ",\"history\":" + history
                + "}";
    }

    private Session requireSession(HttpExchange exchange) {
        String token = sessionToken(exchange);
        if (token == null) return null;
        Session session = sessions.get(token);
        if (session == null || session.expiresAt().isBefore(LocalDateTime.now())) {
            sessions.remove(token);
            return null;
        }
        return session;
    }

    private String sessionToken(HttpExchange exchange) {
        List<String> cookies = exchange.getRequestHeaders().get("Cookie");
        if (cookies == null) return null;
        for (String header : cookies) {
            for (String part : header.split(";")) {
                String[] pair = part.trim().split("=", 2);
                if (pair.length == 2 && SESSION_COOKIE.equals(pair[0])) {
                    return pair[1];
                }
            }
        }
        return null;
    }

    private Map<String, String> readForm(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> form = new HashMap<>();
        if (body.isBlank()) return form;
        for (String pair : body.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            String value = parts.length == 2
                    ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "";
            form.put(key, value);
        }
        return form;
    }

    private BankSystem loadData() {
        if (!Files.exists(DATA_FILE)) {
            System.out.println("Aucune donnée trouvée. Nouveau démarrage...");
            return new BankSystem();
        }
        try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(DATA_FILE))) {
            Object value = in.readObject();
            if (value instanceof BankSystem loaded) {
                System.out.println("Données précédentes chargées depuis " + DATA_FILE.toAbsolutePath());
                return loaded;
            }
            throw new IOException("Format de données inattendu");
        } catch (Exception e) {
            System.err.println("Impossible de charger " + DATA_FILE + " : " + e.getMessage());
            System.err.println("Démarrage avec une base vide, sans écraser le fichier avant la première modification.");
            return new BankSystem();
        }
    }

    private void saveData() {
        try {
            Path absolute = DATA_FILE.toAbsolutePath();
            Path parent = absolute.getParent();
            if (parent != null) Files.createDirectories(parent);
            Path temporary = absolute.resolveSibling(absolute.getFileName() + ".tmp");
            try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(temporary))) {
                out.writeObject(bank);
            }
            try {
                Files.move(temporary, absolute,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException atomicMoveUnavailable) {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Impossible de sauvegarder les données : " + e.getMessage(), e);
        }
    }

    private void sendResource(HttpExchange exchange, String resource, String contentType)
            throws IOException {
        try (InputStream in = BankWebApp.class.getResourceAsStream(resource)) {
            if (in == null) {
                sendJson(exchange, 500, errorJson("Ressource web introuvable : " + resource));
                return;
            }
            byte[] body = in.readAllBytes();
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        }
    }

    private void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private String required(Map<String, String> form, String key) {
        String value = form.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Champ obligatoire manquant : " + key);
        }
        return value;
    }

    private double positiveAmount(Map<String, String> form, String key) {
        try {
            double amount = Double.parseDouble(required(form, key).replace(',', '.'));
            if (!Double.isFinite(amount) || amount <= 0) {
                throw new NumberFormatException();
            }
            return amount;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Le montant doit être un nombre strictement positif.");
        }
    }

    private int parseIndex(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Index de demande invalide.");
        }
    }

    private String errorJson(String message) {
        return "{\"ok\":false,\"message\":\"" + json(message == null ? "Erreur" : message) + "\"}";
    }

    private String stringArrayJson(List<String> values) {
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) out.append(',');
            out.append('"').append(json(values.get(i))).append('"');
        }
        return out.append(']').toString();
    }

    private String money(double amount) {
        return String.format(Locale.FRANCE, "%.2f TND", amount);
    }

    private String number(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private String json(String value) {
        if (value == null) return "";
        StringBuilder out = new StringBuilder();
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }
}

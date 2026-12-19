package bankapp;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;

public class BankSystem implements Serializable {
    private static final long serialVersionUID = 2443733996031989071L;
    private Map<String, Customer> customers = new HashMap<>();
    private List<Request> requests = new ArrayList<>();
    private BankProfit bankProfit = new BankProfit();

    public BankProfit getBankProfit() {
        return bankProfit;
    }

    public void addCustomer(Customer c) {
        customers.put(c.getId(), c);
    }

    public Customer getCustomer(String id) {
        return customers.get(id);
    }

    public Account findAccount(String acc) {
        for (Customer c : customers.values()) {
            if (c.getAccount().getAccountNumber().equals(acc))
                return c.getAccount();
        }
        return null;
    }

    public Customer findCustomerByAccount(String acc) {
        for (Customer c : customers.values()) {
            if (c.getAccount().getAccountNumber().equals(acc)) {
                return c;
            }
        }
        return null;
    }

    public Collection<Customer> getAllCustomers() {
        return customers.values();
    }

    public void removeCustomer(String id) {
        customers.remove(id);
    }

    public void addRequest(Request r) {
        requests.add(r);
    }

    public List<Request> getRequests() {
        return requests;
    }

    public void removeRequest(Request r) {
        requests.remove(r);
    }

    public void addTransferProfit(double amount, String fromAccount, String toAccount) {
        String description = String.format("Transfert de %s à %s", fromAccount, toAccount);
        bankProfit.addTransferProfit(amount, description);
    }

    public void addLoanProfit(double amount, String customerId) {
        String description = String.format("Intérêt prêt client %s", customerId);
        bankProfit.addLoanProfit(amount, description);
    }

    public void addDepositProfit(double amount, String accountNumber) {
        String description = String.format("Dépôt large compte %s", accountNumber);
        bankProfit.addDepositProfit(amount, description);
    }
}

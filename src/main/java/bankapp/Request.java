package bankapp;

import java.io.Serializable;

public class Request implements Serializable {
    private static final long serialVersionUID = 3047044264377706366L;
    public enum Type {
        FERMER_COMPTE, TRANSFERT
    }

    private Type type;
    private Customer customer;
    private double amount;
    private String destination;
    private String status;

    public Request(Type type, Customer customer) {
        this.type = type;
        this.customer = customer;
        this.status = "En attente";
    }

    public Request(Type type, Customer customer, double amount, String destination) {
        this.type = type;
        this.customer = customer;
        this.amount = amount;
        this.destination = destination;
        this.status = "En attente";
    }

    public Type getType() {
        return type;
    }

    public Customer getCustomer() {
        return customer;
    }

    public double getAmount() {
        return amount;
    }

    public String getDestination() {
        return destination;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}

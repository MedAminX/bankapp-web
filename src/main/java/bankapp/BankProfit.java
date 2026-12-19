package bankapp;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class BankProfit implements Serializable {
    private static final long serialVersionUID = -9125885427807413609L;
    private double transferProfits;
    private double loanProfits;
    private double depositProfits;
    private List<ProfitRecord> profitHistory;

    public BankProfit() {
        this.transferProfits = 0;
        this.loanProfits = 0;
        this.depositProfits = 0;
        this.profitHistory = new ArrayList<>();
    }

    public void addTransferProfit(double amount, String description) {
        this.transferProfits += amount;
        profitHistory.add(new ProfitRecord("TRANSFERT", amount, description));
    }

    public void addLoanProfit(double amount, String description) {
        this.loanProfits += amount;
        profitHistory.add(new ProfitRecord("PRÊT", amount, description));
    }

    public void addDepositProfit(double amount, String description) {
        this.depositProfits += amount;
        profitHistory.add(new ProfitRecord("DÉPÔT", amount, description));
    }

    // Getters
    public double getTotalProfits() {
        return transferProfits + loanProfits + depositProfits;
    }

    public double getTransferProfits() {
        return transferProfits;
    }

    public double getLoanProfits() {
        return loanProfits;
    }

    public double getDepositProfits() {
        return depositProfits;
    }

    public List<ProfitRecord> getProfitHistory() {
        return profitHistory;
    }
}

class ProfitRecord implements Serializable {
    private static final long serialVersionUID = 8437799847067488479L;
    private String type;
    private double amount;
    private String description;
    private java.util.Date date;

    public ProfitRecord(String type, double amount, String description) {
        this.type = type;
        this.amount = amount;
        this.description = description;
        this.date = new java.util.Date();
    }

    public String toString() {
        return String.format("%s | %s | %.2f TND | %s", date, type, amount, description);
    }
}
package bankapp;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Date;

public class Account implements Serializable {
    private static final long serialVersionUID = 2973322840791480638L;
    private String accountNumber;
    private double balance;
    private List<Transaction> history = new ArrayList<>();
    private static final double TRANSFER_FEE_RATE = 0.01;

    public Account(String number) {
        this.accountNumber = number;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public double getBalance() {
        return balance;
    }

    public List<Transaction> getHistory() {
        return history;
    }

    public void deposit(double amount) {
        balance += amount;
        history.add(new Transaction("Dépôt", amount));
    }

    public boolean withdraw(double amount) {
        if (amount <= balance) {
            balance -= amount;
            history.add(new Transaction("Retrait", amount));
            return true;
        }
        return false;
    }

    public boolean transfer(Account dest, double amount, BankSystem bankSystem) {
        if (amount <= balance) {
            balance -= amount;
            history.add(new Transaction("Transfert vers " + dest.getAccountNumber(), amount));

            dest.balance += amount;
            dest.history.add(new Transaction("Transfert reçu de " + this.accountNumber, amount));

            return true;
        }
        return false;
    }

    public boolean transferWithFee(Account dest, double amount, BankSystem bankSystem) {
        if (amount <= balance) {
            double transferFee = amount * TRANSFER_FEE_RATE;
            double netAmount = amount - transferFee;

            balance -= amount;

            bankSystem.addTransferProfit(transferFee, this.accountNumber, dest.getAccountNumber());

            dest.balance += netAmount;

            history.add(new Transaction("Transfert vers " + dest.getAccountNumber(), amount));
            history.add(new Transaction("Frais transfert", -transferFee));

            dest.history.add(new Transaction("Transfert reçu de " + this.accountNumber, netAmount));

            System.out.printf("Transfert réussi! Frais: %.2f TND, Montant reçu: %.2f TND\n", transferFee, netAmount);

            return true;
        }
        return false;
    }
}

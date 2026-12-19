package bankapp;

import java.util.Scanner;
import java.util.ArrayList;
import java.util.List;

public class Customer extends User {
    private static final long serialVersionUID = 8056271224636529906L;
    private Account account;
    private List<String> notifications = new ArrayList<>();
    private boolean hasDepositedBefore = false;
    private boolean accountFrozen = false;
    private double loanAmount = 0;
    private double remainingLoan = 0;

    public Customer(String id, String password, String accountNumber) {
        super(id, password);
        this.account = new Account(accountNumber);
    }

    public Account getAccount() {
        return account;
    }

    public List<String> getNotifications() {
        return new ArrayList<>(notifications);
    }

    @Override
    public void afficherMenu(BankSystem banque, Scanner sc) {
        System.out.println("\nBienvenue, " + id + " !");

        while (true) {

            if (remainingLoan <= 0) {
                accountFrozen = false;
            }

            if (accountFrozen && remainingLoan > 0) {
                System.out.println("⚠ Votre compte est gelé !");
            }

            System.out.println("\n*** MENU CLIENT ***");
            System.out.println("1. Voir le solde");
            System.out.println("2. Demander une opération");
            System.out.println("3. Notifications");
            System.out.println("4. Changer le mot de passe");
            System.out.println("5. Se déconnecter");

            System.out.print("Choix: ");
            int choix = Integer.parseInt(sc.nextLine());

            switch (choix) {
                case 1 -> System.out.println("Solde: " + account.getBalance() + " TND");
                case 2 -> demanderOperation(banque, sc);
                case 3 -> afficherNotifications();
                case 4 -> {
                    System.out.print("Entrez l’ancien mot de passe : ");
                    String oldPass = sc.nextLine();
                    System.out.print("Entrez le nouveau mot de passe : ");
                    String newPass = sc.nextLine();

                    if (this.changePassword(oldPass, newPass)) {
                        System.out.println("Mot de passe changé avec succès !");
                    } else {
                        System.out.println("Ancien mot de passe incorrect.");
                    }
                }
                case 5 -> {
                    return;
                }

                default -> System.out.println("Choix invalide!");
            }
        }
    }

    public void addNotification(String msg) {
        notifications.add(msg);
    }

    public void addNotificationIfNotExists(String msg) {
        if (!notifications.contains(msg))
            notifications.add(msg);
    }

    public void afficherNotifications() {
        System.out.println("\n--- Notifications ---");
        boolean hasDisplayed = false;

        if (remainingLoan > 0) {
            System.out.println("⚠ Votre compte est gelé !");
            System.out.println("Montant restant du prêt : " + remainingLoan + " TND");
            System.out.println("Intérêt à payer: " + (remainingLoan * 0.05) + " TND");
            System.out.println("Tapez 'payer' pour rembourser une partie du prêt.");

            hasDisplayed = true;
            Scanner sc = new Scanner(System.in);
            System.out.print("\nVoulez-vous payer une partie du prêt ? (payer / entrer) : ");
            String rep = sc.nextLine().trim().toLowerCase();

            if (rep.equals("payer")) {
                System.out.print("Montant à payer: ");
                double montant;
                try {
                    montant = Double.parseDouble(sc.nextLine());
                } catch (Exception e) {
                    System.out.println("Montant invalide.");
                    montant = 0;
                }
                if (montant > 0)
                    repayLoan(montant);
            }
        }

        if (!notifications.isEmpty()) {
            for (String notif : notifications) {
                System.out.println("• " + notif);
            }

            notifications.clear();
            hasDisplayed = true;
        }

        if (!hasDisplayed) {
            System.out.println("Aucune notification.");
        }
    }

    private void demanderOperation(BankSystem banque, Scanner sc) {
        System.out.println("\n--- Types d'opérations disponibles ---");
        System.out.println("1. Demander la fermeture du compte");
        System.out.println("2. Demander un transfert");
        System.out.println("3. Retour au menu principal");

        System.out.print("Choix: ");
        int choix = Integer.parseInt(sc.nextLine());

        switch (choix) {
            case 1 -> demanderFermeture(banque);
            case 2 -> {
                if (isAccountFrozen()) {
                    System.out.println("Votre compte est gelé : impossible d'envoyer une demande de transfert.");
                    addNotificationIfNotExists("⚠ Votre compte est gelé : remboursez votre prêt pour débloquer.");
                    break;
                }
                System.out.print("Montant: ");
                double montant = Double.parseDouble(sc.nextLine());
                System.out.print("Numéro du compte destination: ");
                String dest = sc.nextLine();
                demanderTransfert(banque, montant, dest);
            }
            case 3 -> {
                return;
            }
            default -> System.out.println("Choix invalide!");
        }
    }

    public void demanderFermeture(BankSystem banque) {
        if (account.getBalance() != 0) {
            System.out.println("Impossible de fermer le compte : le solde doit être égal à 0 TND.");
            return;
        }
        if (remainingLoan > 0) {
            System.out.println("Impossible : vous avez un prêt non remboursé.");
            return;
        }
        banque.addRequest(new Request(Request.Type.FERMER_COMPTE, this));
        System.out.println("Votre demande de fermeture a été envoyée.");
    }

    public void demanderTransfert(BankSystem banque, double montant, String dest) {
        if (remainingLoan > 0) {
            System.out.println("Impossible : vous avez un prêt non remboursé.");
            return;
        }
        banque.addRequest(new Request(Request.Type.TRANSFERT, this, montant, dest));
        System.out.println("Votre demande de transfert a été envoyée.");
    }

    public boolean changePassword(String oldPassword, String newPassword) {
        if (this.password.equals(oldPassword)) {
            this.password = newPassword;
            return true;
        }
        return false;
    }

    public void depositToAccount(double amount) {
        account.deposit(amount);
        if (amount > 0)
            hasDepositedBefore = true;
    }

    public boolean canTakeLoan() {

        if (remainingLoan > 0)
            return false;

        return account.getBalance() == 0 && hasDepositedBefore;
    }

    public void repayLoan(double amount) {
        if (amount <= 0 || remainingLoan <= 0) {
            System.out.println("Aucun remboursement possible.");
            return;
        }

        double surplus = 0;

        if (amount > remainingLoan) {
            surplus = amount - remainingLoan;
            amount = remainingLoan;
        }

        remainingLoan -= amount;

        if (surplus > 0) {
            account.deposit(surplus);
        }

        if (remainingLoan <= 0) {
            remainingLoan = 0;
            accountFrozen = false;

            notifications.removeIf(n -> {
                String s = n.toLowerCase();
                return s.contains("prêt") || s.contains("gel") || s.contains("rembours");
            });

            System.out.println("Vous avez remboursé votre prêt. Votre compte est maintenant débloqué.");

            hasDepositedBefore = true;

        } else {
            System.out.println("---- Paiement effectué ----");
            updateLoanNotification();
        }
    }

    public void repayLoanWithInterest(double amount, BankSystem bankSystem) {
        if (amount <= 0 || remainingLoan <= 0) {
            System.out.println("Aucun remboursement possible.");
            return;
        }

        double interest = remainingLoan * 0.05;
        double totalToPay = remainingLoan + interest;

        System.out.printf("Montant du prêt: %.2f TND, Intérêt: %.2f TND, Total à payer: %.2f TND\n", remainingLoan,
                interest, totalToPay);

        double surplus = 0;
        if (amount > totalToPay) {
            surplus = amount - totalToPay;
            amount = totalToPay;
        }

        if (amount > remainingLoan) {
            double interestPaid = amount - remainingLoan;
            bankSystem.addLoanProfit(interestPaid, this.id);
            System.out.printf("Intérêt payé: %.2f TND\n", interestPaid);
        }

        remainingLoan = Math.max(0, remainingLoan - (amount - (amount > remainingLoan ? interest : 0)));

        if (surplus > 0) {
            account.deposit(surplus);
        }

        if (remainingLoan <= 0) {
            remainingLoan = 0;
            accountFrozen = false;
            notifications.removeIf(n -> {
                String s = n.toLowerCase();
                return s.contains("prêt") || s.contains("gel") || s.contains("rembours");
            });
            System.out.println("Vous avez remboursé votre prêt. Votre compte est maintenant débloqué.");
            hasDepositedBefore = true;
        } else {
            System.out.println("---- Paiement effectué ----");
            updateLoanNotification();
        }
    }

    private void updateLoanNotification() {
        notifications.removeIf(n -> {
            String s = n.toLowerCase();
            return s.contains("remboursé une partie du prêt");
        });
        addNotification("Vous avez remboursé une partie du prêt. Montant restant : " + remainingLoan + " TND");
    }

    public boolean isAccountFrozen() {
        return accountFrozen;
    }

    public boolean hasDepositedBefore() {
        return hasDepositedBefore;
    }

    public double getRemainingLoan() {
        return remainingLoan;
    }

    public double getLoanAmount() {
        return loanAmount;
    }

    public void setHasDepositedBefore(boolean hasDepositedBefore) {
        this.hasDepositedBefore = hasDepositedBefore;
    }

    public void setLoanAmount(double amount) {
        this.loanAmount = amount;
    }

    public void setAccountFrozen(boolean frozen) {
        this.accountFrozen = frozen;
    }

    public void setRemainingLoan(double amount) {
        this.remainingLoan = amount;
    }
}

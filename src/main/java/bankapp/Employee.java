package bankapp;

import java.util.Scanner;
import java.util.ArrayList;
import java.util.List;

public class Employee extends User {
    private static final long serialVersionUID = 8519904899169176590L;
    private static final double LARGE_DEPOSIT_THRESHOLD = 10000.0;
    private static final double LARGE_DEPOSIT_FEE_RATE = 0.02;

    public Employee(String id, String password) {
        super(id, password);
    }

    @Override
    public void afficherMenu(BankSystem banque, Scanner sc) {
        while (true) {
            System.out.println("\n*** MENU EMPLOYÉ ***");
            System.out.println("1. Créer un client");
            System.out.println("2. Toutes les opérations financières");
            System.out.println("3. Voir l'historique d'un compte");
            System.out.println("4. Fermer un compte");
            System.out.println("5. Gérer les notifications");
            System.out.println("6. Voir tous les numéros de comptes clients");
            System.out.println("7. Se déconnecter");

            System.out.print("Choix: ");
            int choix = Integer.parseInt(sc.nextLine());

            switch (choix) {
                case 1 -> creerClient(banque, sc);
                case 2 -> operationsFinancieres(banque, sc);
                case 3 -> voirHistorique(banque, sc);
                case 4 -> fermerCompte(banque, sc);
                case 5 -> gererNotifications(banque, sc);
                case 6 -> afficherTousLesComptes(banque);
                case 7 -> {
                    return;
                }
                default -> System.out.println("Choix invalide!");
            }
        }
    }

    private void creerClient(BankSystem banque, Scanner sc) {
        System.out.print("ID du client: ");
        String id = sc.nextLine();
        System.out.print("Mot de passe: ");
        String pass = sc.nextLine();
        System.out.print("Numéro du compte: ");
        String acc = sc.nextLine();

        banque.addCustomer(new Customer(id, pass, acc));
        System.out.println("Client créé avec succès!");
    }

    private void operationsFinancieres(BankSystem banque, Scanner sc) {
        while (true) {
            System.out.println("\n--- Toutes les opérations financières ---");
            System.out.println("1. Dépôt");
            System.out.println("2. Retrait");
            System.out.println("3. Transfert");
            System.out.println("4. Accorder un prêt");
            System.out.println("5. Retour au menu principal");

            System.out.print("Choix: ");
            int choix = Integer.parseInt(sc.nextLine());

            switch (choix) {
                case 1 -> depotEmploye(banque, sc);
                case 2 -> retraitEmploye(banque, sc);
                case 3 -> transfertEmploye(banque, sc);
                case 4 -> accorderPret(banque, sc);
                case 5 -> {
                    return;
                }
                default -> System.out.println("Choix invalide!");
            }
        }
    }

    private void depotEmploye(BankSystem banque, Scanner sc) {
        System.out.print("Numéro du compte: ");
        String acc = sc.nextLine();
        System.out.print("Montant: ");
        double amount = Double.parseDouble(sc.nextLine());

        Customer client = banque.getAllCustomers().stream()
                .filter(c -> c.getAccount().getAccountNumber().equals(acc))
                .findFirst().orElse(null);

        if (client == null) {
            System.out.println("Compte non trouvé!");
            return;
        }

        if (client.isAccountFrozen()) {
            System.out.println("Impossible de déposer : le compte du client est gelé.");
            client.addNotification("Votre compte est gelé : remboursez votre prêt pour débloquer.");
            return;
        }

        if (amount >= LARGE_DEPOSIT_THRESHOLD) {
            double depositFee = amount * LARGE_DEPOSIT_FEE_RATE;
            double netAmount = amount - depositFee;

            client.depositToAccount(netAmount);
            banque.addDepositProfit(depositFee, acc);

            System.out.printf("Dépôt réussi! Montant déposé: %.2f TND, Frais: %.2f TND\n", netAmount, depositFee);
        } else {
            client.depositToAccount(amount);
            System.out.println("Dépôt réussi!");
        }
    }

    private void retraitEmploye(BankSystem banque, Scanner sc) {
        System.out.print("Numéro du compte: ");
        String acc = sc.nextLine();
        System.out.print("Montant: ");
        double amount = Double.parseDouble(sc.nextLine());

        Customer client = banque.getAllCustomers().stream()
                .filter(c -> c.getAccount().getAccountNumber().equals(acc))
                .findFirst().orElse(null);

        if (client == null) {
            System.out.println("Compte non trouvé!");
            return;
        }

        if (client.isAccountFrozen()) {
            System.out.println("Impossible de faire l'opération : le compte du client est gelé.");
            client.addNotification("Votre compte est gelé : remboursez votre prêt pour débloquer.");
            return;
        }

        if (client.getAccount().withdraw(amount)) {
            System.out.println("Retrait réussi!");
        } else {
            System.out.println("Solde insuffisant!");
        }
    }

    private void transfertEmploye(BankSystem banque, Scanner sc) {
        System.out.print("Compte source: ");
        String from = sc.nextLine();
        System.out.print("Compte destination: ");
        String to = sc.nextLine();
        System.out.print("Montant: ");
        double amount = Double.parseDouble(sc.nextLine());

        Customer client = banque.getAllCustomers().stream()
                .filter(c -> c.getAccount().getAccountNumber().equals(from))
                .findFirst().orElse(null);

        Customer destClient = banque.getAllCustomers().stream()
                .filter(c -> c.getAccount().getAccountNumber().equals(to))
                .findFirst().orElse(null);

        if (client == null || destClient == null) {
            System.out.println("Compte source ou destination non trouvé!");
            return;
        }

        if (client.isAccountFrozen()) {
            System.out.println("Impossible de faire l'opération : le compte du client est gelé.");
            client.addNotification("Votre compte est gelé : remboursez votre prêt pour débloquer.");
            return;
        }

        if (client.getAccount().transferWithFee(destClient.getAccount(), amount, banque)) {
            System.out.println("Transfert réussi avec frais!");
        } else {
            System.out.println("Solde insuffisant!");
        }
    }

    private void accorderPret(BankSystem banque, Scanner sc) {
        System.out.print("Numéro du compte du client: ");
        String acc = sc.nextLine();

        Customer client = banque.getAllCustomers().stream()
                .filter(c -> c.getAccount().getAccountNumber().equals(acc))
                .findFirst().orElse(null);

        if (client == null) {
            System.out.println("Compte non trouvé!");
            return;
        }

        if (!client.canTakeLoan()) {
            System.out.println(
                    "Le client ne peut pas prendre un prêt. Il doit avoir fait un dépôt et son compte doit être vide.");
            return;
        }

        System.out.print("Montant du prêt: ");
        double montant = Double.parseDouble(sc.nextLine());

        client.setLoanAmount(montant);
        client.setRemainingLoan(montant);
        client.setAccountFrozen(true);

        double interest = montant * 0.05;
        banque.addLoanProfit(interest, client.getId());

        client.addNotification("Prêt accordé: " + montant + " TND. Intérêt à payer: " + interest + " TND");
        client.addNotification("Votre compte est maintenant gelé jusqu'au remboursement total du prêt.");
        System.out.printf("Prêt accordé avec succès. Montant: %.2f TND, Intérêt: %.2f TND\n", montant, interest);
        System.out.println("Le compte du client est gelé.");
    }

    private void voirHistorique(BankSystem banque, Scanner sc) {
        System.out.print("Numéro du compte: ");
        String acc = sc.nextLine();

        Customer client = banque.getAllCustomers().stream()
                .filter(c -> c.getAccount().getAccountNumber().equals(acc))
                .findFirst().orElse(null);

        if (client == null) {
            System.out.println("Compte non trouvé!");
            return;
        }

        System.out.println("\n--- Historique des transactions ---");
        client.getAccount().getHistory().forEach(System.out::println);
    }

    private void fermerCompte(BankSystem banque, Scanner sc) {
        System.out.print("Numéro du compte à fermer: ");
        String acc = sc.nextLine();

        Customer clientASupprimer = banque.getAllCustomers().stream()
                .filter(c -> c.getAccount().getAccountNumber().equals(acc))
                .findFirst().orElse(null);

        if (clientASupprimer != null) {
            if (clientASupprimer.getAccount().getBalance() != 0) {
                System.out.println("Impossible de fermer le compte : le solde doit être égal à 0 TND.");
                return;
            }
            if (clientASupprimer.getRemainingLoan() > 0) {
                System.out.println("Impossible de fermer le compte : le client a un prêt non remboursé !");
                return;
            }
            banque.removeCustomer(clientASupprimer.getId());
            System.out.println("Compte fermé avec succès!");
        } else {
            System.out.println("Compte non trouvé!");
        }
    }

    private void gererNotifications(BankSystem banque, Scanner sc) {
        List<Request> reqs = new ArrayList<>(banque.getRequests());
        if (reqs.isEmpty()) {
            System.out.println("Aucune notification pour le moment.");
            return;
        }

        for (Request r : reqs) {
            Customer c = r.getCustomer();
            System.out.println("\nDemande de " + c.getId());
            System.out.println("Type: " + r.getType());
            if (r.getType() == Request.Type.TRANSFERT) {
                System.out.println("Montant: " + r.getAmount());
                System.out.println("Destination: " + r.getDestination());
            }

            System.out.print("Accepter (O/N) ? ");
            String choix = sc.nextLine().toUpperCase();

            if (choix.equals("O")) {
                if (r.getType() == Request.Type.FERMER_COMPTE) {
                    banque.removeCustomer(c.getId());
                    r.setStatus("Accepté");
                    c.addNotification("Votre compte a été fermé par l'employé.");
                } else if (r.getType() == Request.Type.TRANSFERT) {
                    Account source = c.getAccount();
                    Account dest = banque.findAccount(r.getDestination());
                    if (dest != null) {
                        if (source.transferWithFee(dest, r.getAmount(), banque)) {
                            r.setStatus("Accepté");
                            c.addNotification("Votre transfert a été effectué avec succès.");
                        } else {
                            r.setStatus("Refusé");
                            c.addNotification("Votre transfert a échoué (solde insuffisant).");
                        }
                    } else {
                        r.setStatus("Refusé");
                        c.addNotification("Compte destination non trouvé.");
                    }
                }
            } else {
                r.setStatus("Refusé");
                c.addNotification("Votre demande a été refusée par l'employé.");
            }

            banque.removeRequest(r);
        }
    }

    private void afficherTousLesComptes(BankSystem banque) {
        System.out.println("\n--- Numéros de comptes clients ---");
        for (Customer c : banque.getAllCustomers()) {
            System.out.println("Client: " + c.getId() + " | Compte: " + c.getAccount().getAccountNumber());
        }
    }
}

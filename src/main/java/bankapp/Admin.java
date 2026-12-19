package bankapp;

import java.util.Scanner;

public class Admin extends User {
    private static final long serialVersionUID = -2032874335779750170L;
    public Admin(String id, String password) {
        super(id, password);
    }

    @Override
    public void afficherMenu(BankSystem banque, Scanner sc) {
        while (true) {
            System.out.println("\n*** MENU ADMINISTRATEUR ***");
            System.out.println("1. Voir les profits de la banque");
            System.out.println("2. Voir l'historique des profits");
            System.out.println("3. Voir tous les clients");
            System.out.println("4. Voir l'état du système");
            System.out.println("5. Se déconnecter");

            System.out.print("Choix: ");
            int choix = Integer.parseInt(sc.nextLine());

            switch (choix) {
                case 1 -> afficherProfits(banque);
                case 2 -> afficherHistoriqueProfits(banque);
                case 3 -> afficherTousClients(banque);
                case 4 -> afficherEtatSysteme(banque);
                case 5 -> {
                    return;
                }
                default -> System.out.println("Choix invalide!");
            }
        }
    }

    private void afficherProfits(BankSystem banque) {
        BankProfit profits = banque.getBankProfit();
        double total = profits.getTotalProfits();

        System.out.println("\n=== PROFITS DE LA BANQUE ===");
        System.out.printf("Profits des transferts: %.2f TND\n", profits.getTransferProfits());
        System.out.printf("Profits des prêts: %.2f TND\n", profits.getLoanProfits());
        System.out.printf("Profits des dépôts larges: %.2f TND\n", profits.getDepositProfits());
        System.out.printf("TOTAL DES PROFITS: %.2f TND\n", total);
        System.out.println("============================");
    }

    private void afficherHistoriqueProfits(BankSystem banque) {
        System.out.println("\n=== HISTORIQUE DES PROFITS ===");
        BankProfit profits = banque.getBankProfit();
        if (profits.getProfitHistory().isEmpty()) {
            System.out.println("Aucun profit enregistré pour le moment.");
        } else {
            profits.getProfitHistory().forEach(System.out::println);
        }
    }

    private void afficherTousClients(BankSystem banque) {
        System.out.println("\n=== LISTE DES CLIENTS ===");
        for (Customer client : banque.getAllCustomers()) {
            System.out.printf("ID: %s | Compte: %s | Solde: %.2f TND | Prêt: %.2f TND\n",
                    client.getId(),
                    client.getAccount().getAccountNumber(),
                    client.getAccount().getBalance(),
                    client.getRemainingLoan());
        }
    }

    private void afficherEtatSysteme(BankSystem banque) {
        System.out.println("\n=== ÉTAT DU SYSTÈME ===");
        System.out.println("Nombre de clients: " + banque.getAllCustomers().size());
        System.out.println("Nombre de demandes en attente: " + banque.getRequests().size());

        double totalSolde = 0;
        double totalPrets = 0;
        for (Customer client : banque.getAllCustomers()) {
            totalSolde += client.getAccount().getBalance();
            totalPrets += client.getRemainingLoan();
        }

        System.out.printf("Solde total des clients: %.2f TND\n", totalSolde);
        System.out.printf("Total des prêts en cours: %.2f TND\n", totalPrets);
        System.out.printf("Profits totaux de la banque: %.2f TND\n", banque.getBankProfit().getTotalProfits());
    }
}
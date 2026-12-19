package bankapp;

import java.io.*;
import java.util.Scanner;

public class BankApp {

    static Scanner sc = new Scanner(System.in);
    static BankSystem bank;
    static final String FILE_NAME = "bank_data.txt";
    static Employee employee = new Employee("employe", "employe");
    static Admin admin = new Admin("admin", "admin");

    public static void main(String[] args) {
        loadData();

        while (true) {
            System.out.println("\n=== Système Bancaire ===");
            System.out.println("1. Connexion Admin");
            System.out.println("2. Connexion Employé");
            System.out.println("3. Connexion Client");
            System.out.println("4. Sauvegarder & Quitter");
            System.out.print("Choix: ");
            int choix = Integer.parseInt(sc.nextLine());

            switch (choix) {
                case 1 -> adminLogin();
                case 2 -> employeeLogin();
                case 3 -> clientLogin();
                case 4 -> {
                    saveData();
                    System.exit(0);
                }
                default -> System.out.println("Choix invalide!");
            }
        }
    }

    static void adminLogin() {
        System.out.print("Nom d'utilisateur Admin: ");
        String user = sc.nextLine();
        System.out.print("Mot de passe: ");
        String pass = sc.nextLine();
        if (!admin.login(pass) || !admin.getId().equals(user)) {
            System.out.println("Identifiants invalides pour l'admin!");
        } else {
            admin.afficherMenu(bank, sc);
        }
    }

    static void employeeLogin() {
        System.out.print("Nom d'utilisateur Employé: ");
        String user = sc.nextLine();
        System.out.print("Mot de passe: ");
        String pass = sc.nextLine();
        if (!employee.login(pass) || !employee.getId().equals(user)) {
            System.out.println("Identifiants invalides pour l'employé!");
        } else {
            employee.afficherMenu(bank, sc);
        }
    }

    static void clientLogin() {
        System.out.print("ID du client: ");
        String id = sc.nextLine();
        System.out.print("Mot de passe: ");
        String pass = sc.nextLine();

        Customer c = bank.getCustomer(id);
        if (c == null || !c.login(pass)) {
            System.out.println("Identifiants invalides!");
            return;
        }

        c.afficherNotifications();
        c.afficherMenu(bank, sc);
    }

    static void saveData() {
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(FILE_NAME))) {
            out.writeObject(bank);
            System.out.println("Données sauvegardées avec succès!");
        } catch (Exception e) {
            System.out.println("Erreur lors de la sauvegarde: " + e.getMessage());
        }
    }

    static void loadData() {
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(FILE_NAME))) {
            bank = (BankSystem) in.readObject();
            System.out.println("Données précédentes chargées.");
        } catch (Exception e) {
            bank = new BankSystem();
            System.out.println("Aucune donnée trouvée. Nouveau démarrage...");
        }
    }
}

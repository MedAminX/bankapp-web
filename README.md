# BankApp Web

Version locale avec interface web du projet bancaire Java initialement utilisable
uniquement dans le terminal.

L'interface réutilise les classes métier existantes (`BankSystem`, `Customer`,
`Account`, `Request`, `BankProfit`) et ajoute un serveur HTTP intégré au JDK.
Aucun Maven, Gradle, Tomcat ou framework externe n'est nécessaire.

Le projet répond à un problème de gestion bancaire quotidienne : demandes
clients manuelles, transferts et fermetures lents, suivi des prêts et des
remboursements, notifications dispersées et manque de visibilité sur les
profits. Il organise le travail entre trois acteurs : l'administrateur
supervise, l'employé exécute et valide, et le client consulte son compte et
soumet ses demandes.

## Conception

### Diagramme de cas d'utilisation

![Diagramme de cas d'utilisation](docs/diagramme-cas-utilisation.jpeg)

### Diagramme de classes

![Diagramme de classes](docs/diagramme-classes.jpeg)

## Lancer l'interface web

Prérequis : **JDK 17 ou plus récent**.

### Windows

Double-cliquez sur :

```text
run-web.bat
```

Le navigateur s'ouvre sur :

```text
http://localhost:8080
```

### Linux / macOS

```bash
chmod +x run-web.sh
./run-web.sh
```

Puis ouvrez `http://localhost:8080`.

## Comptes locaux de démonstration

| Rôle | Identifiant | Mot de passe |
|---|---|---|
| Administrateur | `admin` | `admin` |
| Employé | `employe` | `employe` |
| Client | créé par l'employé | défini à la création |

Le serveur écoute uniquement sur `127.0.0.1`. Ne l'exposez pas sur Internet
avec ces identifiants de démonstration.

Vous pouvez changer les comptes administrateur et employé avec les variables
d'environnement `BANK_ADMIN_ID`, `BANK_ADMIN_PASSWORD`, `BANK_EMPLOYEE_ID` et
`BANK_EMPLOYEE_PASSWORD`. Le port peut être changé avec `PORT`.

## Fonctionnalités web

- Connexion séparée administrateur, employé et client.
- Administrateur : clients, soldes, prêts, profits et demandes.
- Employé : création de client, dépôt, retrait, transfert, prêt, fermeture de
  compte et traitement des demandes.
- Client : solde, notifications, historique, demande de transfert, demande de
  fermeture, remboursement de prêt et changement de mot de passe.
- Sauvegarde automatique après chaque modification dans `bank_data.txt`.
- Interface responsive, sans ressource externe.

Les règles métier d'origine sont conservées, notamment :

- frais de transfert de 1 % ;
- frais de 2 % pour un dépôt d'au moins 10 000 TND ;
- compte gelé pendant un prêt ;
- prêt possible seulement après un premier dépôt, avec un solde de 0 TND et
  aucun prêt en cours.

## Lancer encore la version terminal

Sous Windows, double-cliquez sur `run-terminal.bat`.

Manuellement :

```bash
mkdir -p out
find src/main/java -name '*.java' > sources.txt
javac -encoding UTF-8 -d out @sources.txt
cp -R src/main/resources/. out/
java -cp out bankapp.BankApp
```

## Structure

```text
bankapp-web/
├── src/main/java/bankapp/
│   ├── BankApp.java          # ancien point d'entrée terminal
│   ├── BankWebApp.java       # serveur localhost et API
│   └── ...                   # classes métier d'origine
├── src/main/resources/web/
│   ├── index.html
│   ├── styles.css
│   └── app.js
├── docs/
│   ├── diagramme-cas-utilisation.jpeg
│   └── diagramme-classes.jpeg
├── run-web.bat
├── run-web.sh
├── run-terminal.bat
└── bank_data.txt             # données locales, à ne pas publier
```

## Limites connues

Ce projet reste une démonstration pédagogique locale :

- les mots de passe clients sont encore stockés dans l'objet sérialisé, sans
  hachage ;
- la persistance utilise la sérialisation Java dans `bank_data.txt`, pas une
  base de données ;
- il n'y a ni HTTPS, ni protection CSRF complète, ni journal d'audit ;
- les montants utilisent `double`, alors qu'une application financière réelle
  devrait utiliser `BigDecimal`.

Pour une version publiable ou déployable, il faudrait migrer vers une vraie
base de données, hacher les mots de passe, ajouter des tests automatisés et
séparer clairement les couches métier, service et présentation.

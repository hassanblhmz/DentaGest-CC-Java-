# DentaGest

Application de bureau pour la gestion d'un cabinet dentaire : patients, rendez-vous, consultations et actes, facturation et caisse, ordonnances et certificats, tableau de bord.

Projet universitaire EMSI — Programmation Orientée Objet 3 (Java avancé).

> **État du projet (13/11/2026) :** les fondations et le module M1 (authentification et utilisateurs) sont écrits et testés. Les modules M2 à M7 restent à développer ; leurs entrées de menu affichent pour l'instant un écran d'attente. Le détail est dans la section [Avancement](#avancement).

## Avancement

| Étape | Contenu | État |
|---|---|---|
| Environnement | Maven, dépendances, dépôt Git | Fait |
| Base de données | `sql/schema.sql` (toutes les tables) et `sql/data.sql` (jeu de test complet) | Fait, vérifié sur MySQL 8.4 |
| Fondations | classes métier de tous les modules, exceptions, connexion JDBC, transactions, hachage BCrypt, tableau des droits (section 4) | Fait |
| M1 — Authentification et utilisateurs | EF-01 connexion et blocage d'une minute après 3 échecs, EF-02 gestion des comptes, EF-03 déconnexion et changement de mot de passe | Fait (voir « Reste à vérifier ») |
| M2 — Patients | EF-04 à EF-08 | À faire |
| M3 — Rendez-vous et agendas | EF-09 à EF-13 | À faire |
| M4 — Consultations et actes | EF-14 à EF-16 | À faire |
| M5 — Facturation et caisse | EF-17 à EF-20 | À faire |
| M6 — Documents PDF | EF-21 à EF-23 | À faire |
| M7 — Tableau de bord | EF-24 à EF-27 | À faire |
| Rapport | diagramme de classes, modèle de la base, manuel d'utilisation | À faire |

**Tests automatiques :** 134 tests JUnit 5, tous réussis (125 tests unitaires sans base de données, 9 tests d'intégration JDBC sur MySQL).

**Reste à vérifier sur ce qui est fait :**

- les écrans Swing (connexion, fenêtre principale, gestion des utilisateurs) compilent mais n'ont pas encore été essayés à la main ;
- le code de cette étape n'a pas encore été relu.

## Technologies

| Élément | Version |
|---|---|
| Java (JDK) | 21 (Eclipse Temurin 21.0.13) |
| Maven | 3.9.6 |
| MySQL | 8.4 LTS (compatible MySQL 8.x) |
| Interface graphique | Swing |
| Accès aux données | JDBC pur (`PreparedStatement`, transactions), sans ORM |
| Pilote JDBC | `com.mysql:mysql-connector-j` 9.1.0 |
| PDF | OpenPDF 2.0.3 |
| Hachage des mots de passe | jBCrypt 0.4 |
| Tests | JUnit 5 (`junit-jupiter` 5.13.4) |

## Prérequis

- JDK 21 installé et `JAVA_HOME` pointant dessus (`java -version` doit afficher 21)
- Maven 3.9+ dans le `PATH` (`mvn -v`)
- Serveur MySQL 8 démarré sur `localhost:3306`

## Structure du projet

```
DentaGest/
├─ pom.xml
├─ sql/
│  ├─ schema.sql        création de la base « dentagest » (toutes les tables)
│  └─ data.sql          jeu de données de test (dates relatives au jour du chargement)
└─ src/
   ├─ main/java/ma/emsi/dentagest/
   │  ├─ App.java                  point d'entrée
   │  ├─ ContexteApplication.java  assemble les DAO, la session et les services
   │  ├─ model/         classes métier (Personne → Patient, Utilisateur → Dentiste…), énumérations, droits
   │  ├─ dao/           interfaces DAO ; dao/jdbc : implémentations JDBC et transactions
   │  ├─ service/       règles de gestion, contrôle des droits, transactions
   │  ├─ exception/     exceptions métier personnalisées
   │  ├─ ui/            fenêtres, panneaux et boîtes de dialogue Swing
   │  └─ util/          connexion BD, hachage des mots de passe, textes
   ├─ main/resources/
   │  └─ db.properties  paramètres de connexion à la base
   └─ test/java/ma/emsi/dentagest/   tests JUnit 5
```

## Installation

### 1. Créer la base de données

```bash
mysql -u root -p < sql/schema.sql
mysql -u root -p < sql/data.sql
```

Attention : `schema.sql` recrée toutes les tables et `data.sql` les vide avant de les remplir. Les données déjà présentes dans la base `dentagest` sont perdues.

### 2. Configurer la connexion

Modifier `src/main/resources/db.properties` selon votre installation MySQL :

```properties
db.url=jdbc:mysql://localhost:3306/dentagest?serverTimezone=Africa/Casablanca
db.user=root
db.password=root
```

Sans recompiler, on peut aussi placer un fichier `db.properties` dans le dossier de lancement, ou passer les options `-Ddentagest.db.url=...`, `-Ddentagest.db.user=...` et `-Ddentagest.db.password=...` à la commande `java`.

### 3. Compiler

```bash
mvn clean package
```

Le jar exécutable (avec toutes ses dépendances) est généré dans `target/dentagest-1.0.0.jar`.

### 4. Lancer

```bash
java -jar target/dentagest-1.0.0.jar
```

## Comptes de test

Fournis par `sql/data.sql`. Les mots de passe sont stockés hachés (BCrypt).

| Profil | Login | Mot de passe |
|---|---|---|
| Administrateur | `admin` | `admin123` |
| Dentiste | `dr.alami` | `dentiste123` |
| Dentiste | `dr.bennani` | `dentiste123` |
| Secrétaire | `secretaire` | `secret123` |
| Secrétaire (compte désactivé) | `n.fassi` | `secret123` |

## Tests

```bash
# tests unitaires (aucune base nécessaire)
mvn test

# avec les tests d'intégration JDBC (base créée par schema.sql puis data.sql)
mvn test -Ddentagest.test.bd=true
```

Les tests d'intégration créent des comptes dont le login commence par `test.` et les suppriment à la fin.

## Dépannage

**Erreur `PKIX path building failed` ou `SSL certificate problem` lors du téléchargement des dépendances Maven ou d'un `git push`.**
Un antivirus qui inspecte le trafic HTTPS (par exemple Avast) remplace les certificats par le sien, que Java ne reconnaît pas. Solution sous Windows, sans désactiver l'antivirus :

```powershell
# Maven : utiliser le magasin de certificats Windows
[Environment]::SetEnvironmentVariable('MAVEN_OPTS','-Djavax.net.ssl.trustStoreType=Windows-ROOT','User')
# Git : utiliser le magasin de certificats Windows
git config http.sslBackend schannel
```

Rouvrir le terminal après la modification.

**Message « Impossible de joindre la base de données » à la connexion.**
Le serveur MySQL n'est pas démarré, ou l'adresse de `db.properties` est fausse. Sous Windows, démarrer le service `MySQL84` depuis l'outil « Services ».

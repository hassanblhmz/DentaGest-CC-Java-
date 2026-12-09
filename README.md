# DentaGest

Application de bureau pour la gestion d'un cabinet dentaire : patients, rendez-vous, consultations et actes, facturation et caisse, ordonnances et certificats, tableau de bord.

Projet universitaire EMSI — Programmation Orientée Objet 3 (Java avancé).

> **État du projet (09/12/2026) :** les sept modules M1 à M7 sont écrits et testés : toutes les exigences « Essentiel » et « Souhaitable » du cahier des charges sont couvertes. Il reste le rapport. Le détail est dans la section [Avancement](#avancement).

## Avancement

| Étape | Contenu | État |
|---|---|---|
| Environnement | Maven, dépendances, dépôt Git | Fait |
| Base de données | `sql/schema.sql` (toutes les tables) et `sql/data.sql` (jeu de test complet) | Fait, vérifié sur MySQL 8 |
| Fondations | classes métier, exceptions, connexion JDBC, transactions, hachage BCrypt, tableau des droits (section 4) | Fait |
| M1 — Authentification et utilisateurs | EF-01 connexion et blocage d'une minute après 3 échecs, EF-02 gestion des comptes, EF-03 déconnexion et changement de mot de passe | Fait |
| M2 — Patients | EF-04 fiche et numéro de dossier automatique, EF-05 recherche, filtre et tri, EF-06 antécédents et allergies en tête du dossier, EF-07 historique complet, EF-08 archivage | Fait |
| M3 — Rendez-vous et agendas | EF-09 créer, déplacer, annuler, EF-10 agenda jour et semaine, EF-11 refus des chevauchements, EF-12 statuts, EF-13 rendez-vous du jour au démarrage et alerte 15 minutes avant | Fait |
| M4 — Consultations et actes | EF-14 consultation (avec ou sans rendez-vous), EF-15 actes avec la dent (11 à 48), EF-16 catalogue des actes | Fait |
| M5 — Facturation et caisse | EF-17 facture calculée depuis les actes, EF-18 paiements multiples et reste à payer, EF-19 factures non soldées, EF-20 état de caisse par mode | Fait |
| M6 — Documents | EF-21 ordonnance, EF-22 certificat (motif, repos), EF-23 export PDF des factures, ordonnances et certificats | Fait |
| M7 — Tableau de bord | EF-24 CA par jour et par mois, consultations, impayés, EF-25 actes les plus réalisés et activité par dentiste, EF-26 graphiques JFreeChart, EF-27 export CSV des patients et des factures | Fait |
| Rapport | diagramme de classes, modèle de la base, manuel d'utilisation | À faire |

**Tests automatiques :** 237 tests JUnit 5, tous réussis : 222 tests unitaires sans base de données (couche service avec des DAO en mémoire, modèle, utilitaires) et 15 tests d'intégration JDBC sur MySQL.

**Reste à vérifier :**

- les écrans ont été ouverts et contrôlés pour les trois profils, et chaque parcours (patient, rendez-vous, consultation, ordonnance, facture, paiement, caisse, PDF) a été exécuté de bout en bout sur la base ; il faut encore faire le tour complet à la main, en cliquant chaque bouton, avant la soutenance ;
- le premier `mvn clean package` télécharge JFreeChart (nouvelle dépendance).

## Règles et choix de conception

**Règles de gestion.** Chaque règle est appliquée dans la couche service, et non seulement par l'interface :

| Règle | Où | Comment |
|---|---|---|
| RG-01 numéro de dossier unique et immuable | `PatientService`, `SequenceDaoJdbc` | compteur `sequence_numero` lu en `SELECT … FOR UPDATE` dans la transaction de création ; `Patient.setNumeroDossier` refuse un changement |
| RG-02 pas de chevauchement, 30 min par défaut | `RendezVousService` | agenda du dentiste verrouillé (`FOR UPDATE`), puis recherche d'un conflit avec `RendezVous.chevauche` ; un rendez-vous annulé libère son créneau |
| RG-03 ni dans le passé, ni hors horaires | `RendezVousService`, `HorairesCabinet` | lundi–vendredi 9 h–19 h, samedi 9 h–13 h, dimanche fermé |
| RG-04 prix figé au moment de l'acte | `ActeRealise`, `ConsultationService` | le tarif est copié dans `prix_applique` ; un acte déjà enregistré garde son prix quand on modifie la consultation |
| RG-05 montant = somme des actes | `FacturationService` | une consultation facturée ne peut plus changer d'actes (ses observations restent modifiables) |
| RG-06 paiement positif et plafonné | `FacturationService` | facture verrouillée pendant la transaction ; `PaiementInvalideException` sinon |
| RG-07 archiver plutôt que supprimer | `PatientService` | suppression refusée dès qu'il existe un rendez-vous ou une consultation |
| RG-08 mots de passe hachés | `MotDePasseUtil` | BCrypt |

**Confidentialité des données médicales.** Le tableau des droits réserve l'historique médical au dentiste. Les antécédents, les allergies et les observations des consultations ne sont donc ni affichés ni modifiables pour la secrétaire et l'administrateur : les services les retirent des objets avant de les transmettre à l'interface (classe `Confidentialite`). Quand la secrétaire modifie une fiche, les antécédents et allergies déjà saisis par le dentiste sont conservés.

**Droits « son agenda » et « son activité ».** Un dentiste ne voit et ne gère que ses propres rendez-vous, ne modifie que ses propres consultations et ne rédige que les documents de ses consultations. Son tableau de bord ne porte que sur son activité.

**Chiffre d'affaires.** Le tableau de bord compte le montant facturé, à la date de la facture. Les impayés sont le reste à payer de toutes les factures non soldées, quelle que soit leur date.

## Notions du module mises en œuvre

| Chapitre | Où le trouver |
|---|---|
| 1 · POO | `Personne → Patient`, `Personne → Utilisateur → Dentiste, Secretaire, Administrateur` ; `DocumentMedical → Ordonnance, Certificat` (classe abstraite) ; une interface DAO par entité ; `DialogueFormulaire` (méthode gabarit) |
| 2 · Exceptions | `MetierException` et ses sous-classes : `RendezVousChevauchementException`, `PaiementInvalideException`, `AuthentificationException`, `ValidationException`… ; `DaoException` pour les erreurs techniques |
| 3 · Collections | agenda d'un dentiste en `Map<LocalDate, List<RendezVous>>` (`Agenda`, `TreeMap`) ; `EnumMap` pour les droits, les horaires et la caisse ; ensemble concurrent des alertes déjà données ; `equals` et `hashCode` dans `Entite` |
| 4 · Lambdas | `Comparator` (`FiltresPatient.PAR_NOM`), `Predicate` combinés (`FiltresPatient.contient(...).and(...)`), colonnes des tables et des exports CSV décrites par des fonctions (`ModeleTable`, `ExportCsv`), écouteurs de l'interface |
| 5 · Streams | `TableauDeBord.calculer` (`groupingBy`, `reducing`, `counting`, `summingInt`, moyenne), `EtatCaisse.calculer`, chargement groupé des actes et des paiements dans les DAO |
| 6 · Multithreading | `TacheFond` (SwingWorker) pour tous les accès à la base, les PDF et les statistiques ; `SurveillanceRendezVous` (`ScheduledExecutorService`) pour l'alerte 15 minutes avant ; transactions par thread (`ThreadLocal`) |
| 7 · Interface et BDD | écrans Swing, agenda dessiné à la main (`VueAgenda`), JDBC avec `PreparedStatement` uniquement, transactions (facture et paiement ensemble, consultation et actes ensemble) |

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
| Graphiques | JFreeChart 1.5.5 |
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
   │  ├─ model/         classes métier (Personne → Patient, Utilisateur → Dentiste…), agenda, horaires,
   │  │                 état de caisse, énumérations, droits
   │  ├─ dao/           une interface DAO par entité ; dao/jdbc : implémentations JDBC et transactions
   │  ├─ service/       un service par module (PatientService, RendezVousService, ConsultationService,
   │  │                 CatalogueService, FacturationService, DocumentService, TableauDeBordService),
   │  │                 filtres, saisies, alerte des rendez-vous
   │  ├─ exception/     exceptions métier personnalisées
   │  ├─ ui/            fenêtres, écrans des modules, boîtes de dialogue, agenda, graphiques
   │  └─ util/          connexion BD, hachage, formats, génération PDF (OpenPDF), export CSV
   ├─ main/resources/
   │  ├─ db.properties       paramètres de connexion à la base
   │  └─ cabinet.properties  coordonnées du cabinet imprimées sur les PDF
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

Les tests d'intégration créent des comptes dont le login commence par `test.` et les suppriment à la fin. Ceux des modules M2 à M6 (`ModulesDaoJdbcTest`) s'exécutent dans une transaction annulée à la fin de chaque test : la base retrouve son état de départ. Ils attendent une base fraîchement chargée par `schema.sql` puis `data.sql`.

## Parcours de démonstration

Après avoir chargé `data.sql` le jour même :

1. **secretaire** : l'accueil liste les rendez-vous du jour ; dans *Rendez-vous*, double-cliquer sur un créneau libre pour planifier, puis essayer un créneau déjà pris (refus EF-11) ; dans *Patients*, créer un dossier (numéro attribué automatiquement) ;
2. **dr.alami** : dans *Consultations*, double-cliquer sur un rendez-vous du jour, ajouter des actes avec la dent ; les allergies du patient s'affichent en tête ; rédiger ensuite une ordonnance et un certificat ;
3. **secretaire** : dans *Facturation › À facturer*, générer la facture avec un premier paiement, puis solder la facture ; consulter l'onglet *Caisse du jour* et imprimer l'état de caisse ;
4. **admin** : *Tableau de bord* (graphiques), *Catalogue des actes* (changer un tarif ne modifie pas les factures existantes, RG-04).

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

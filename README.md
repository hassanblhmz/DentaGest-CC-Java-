# DentaGest

Application de bureau pour la gestion d'un cabinet dentaire : patients, rendez-vous, consultations et actes, facturation et caisse, ordonnances et certificats, tableau de bord.

Projet universitaire EMSI — Programmation Orientée Objet 3 (Java avancé).

> **État du projet :** environnement prêt (outils, dépendances, dépôt Git). Le développement de l'application n'a pas encore commencé ; les sections marquées *à compléter* seront remplies au fil du projet.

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

## Prérequis

- JDK 21 installé et `JAVA_HOME` pointant dessus (`java -version` doit afficher 21)
- Maven 3.9+ dans le `PATH` (`mvn -v`)
- Serveur MySQL 8 démarré sur `localhost:3306`

## Structure du projet

```
DentaGest/
├─ pom.xml
├─ sql/
│  ├─ schema.sql        création de la base « dentagest » (à compléter)
│  └─ data.sql          données de test (à compléter)
└─ src/main/
   ├─ java/ma/emsi/dentagest/
   │  ├─ App.java       point d'entrée
   │  ├─ model/         entités métier et énumérations
   │  ├─ dao/           interfaces DAO + implémentations JDBC
   │  ├─ service/       règles métier et transactions
   │  ├─ exception/     exceptions métier personnalisées
   │  ├─ ui/            fenêtres et panneaux Swing
   │  └─ util/          connexion BD, hachage, génération PDF
   └─ resources/
      └─ db.properties  paramètres de connexion à la base
```

## Installation

### 1. Créer la base de données

```bash
mysql -u root -p < sql/schema.sql
mysql -u root -p < sql/data.sql
```

### 2. Configurer la connexion

Modifier `src/main/resources/db.properties` selon votre installation MySQL :

```properties
db.url=jdbc:mysql://localhost:3306/dentagest?serverTimezone=Africa/Casablanca
db.user=root
db.password=root
```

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

*À compléter* — un administrateur, deux dentistes et une secrétaire seront fournis par `sql/data.sql`.

| Profil | Login | Mot de passe |
|---|---|---|
| Administrateur | — | — |
| Dentiste | — | — |
| Dentiste | — | — |
| Secrétaire | — | — |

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

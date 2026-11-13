-- =====================================================================
--  DentaGest - creation de la base de donnees (MySQL 8)
--
--  Utilisation :   mysql -u root -p < sql/schema.sql
--                  mysql -u root -p < sql/data.sql      (jeu de test)
--
--  ATTENTION : ce script recree toutes les tables. Les donnees deja
--  presentes dans la base « dentagest » sont perdues.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS dentagest
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE dentagest;

SET NAMES utf8mb4;

-- Suppression dans l'ordre inverse des dependances (cles etrangeres)
DROP TABLE IF EXISTS certificat;
DROP TABLE IF EXISTS ordonnance;
DROP TABLE IF EXISTS paiement;
DROP TABLE IF EXISTS facture;
DROP TABLE IF EXISTS acte_realise;
DROP TABLE IF EXISTS consultation;
DROP TABLE IF EXISTS rendez_vous;
DROP TABLE IF EXISTS acte;
DROP TABLE IF EXISTS patient;
DROP TABLE IF EXISTS utilisateur;
DROP TABLE IF EXISTS sequence_numero;

-- ---------------------------------------------------------------------
--  Utilisateurs de l'application (M1)
--  Une seule table pour les trois profils : la colonne « profil »
--  indique la sous-classe Java (Administrateur, Dentiste, Secretaire).
--  RG-08 : seul le hache BCrypt du mot de passe est stocke (60 caracteres).
-- ---------------------------------------------------------------------
CREATE TABLE utilisateur (
    id                      INT UNSIGNED NOT NULL AUTO_INCREMENT,
    login                   VARCHAR(50)  NOT NULL,
    empreinte_mot_de_passe  CHAR(60)     CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    profil                  ENUM('ADMINISTRATEUR', 'DENTISTE', 'SECRETAIRE') NOT NULL,
    nom                     VARCHAR(60)  NOT NULL,
    prenom                  VARCHAR(60)  NOT NULL,
    telephone               VARCHAR(20)  NULL,
    specialite              VARCHAR(80)  NULL COMMENT 'Renseignee pour les dentistes uniquement',
    actif                   BOOLEAN      NOT NULL DEFAULT TRUE,
    date_creation           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_utilisateur_login UNIQUE (login)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Patients (M2)
--  RG-01 : numero de dossier unique et immuable.
--  RG-07 : un patient n'est jamais supprime s'il a un historique,
--          il est archive (colonne « archive »).
-- ---------------------------------------------------------------------
CREATE TABLE patient (
    id              INT UNSIGNED NOT NULL AUTO_INCREMENT,
    numero_dossier  VARCHAR(20)  NOT NULL,
    nom             VARCHAR(60)  NOT NULL,
    prenom          VARCHAR(60)  NOT NULL,
    cin             VARCHAR(20)  NULL COMMENT 'NULL pour un mineur sans CIN',
    date_naissance  DATE         NOT NULL,
    sexe            ENUM('M', 'F') NOT NULL,
    telephone       VARCHAR(20)  NULL,
    adresse         VARCHAR(255) NULL,
    antecedents     TEXT         NULL,
    allergies       TEXT         NULL,
    archive         BOOLEAN      NOT NULL DEFAULT FALSE,
    date_creation   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_patient_numero_dossier UNIQUE (numero_dossier),
    CONSTRAINT uq_patient_cin UNIQUE (cin),
    INDEX idx_patient_nom (nom, prenom),
    INDEX idx_patient_telephone (telephone)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Catalogue des actes (M4, EF-16)
--  Un acte retire du catalogue est desactive, jamais supprime, pour
--  conserver l'historique des actes realises.
-- ---------------------------------------------------------------------
CREATE TABLE acte (
    code     VARCHAR(10)   NOT NULL,
    libelle  VARCHAR(120)  NOT NULL,
    tarif    DECIMAL(10,2) NOT NULL,
    actif    BOOLEAN       NOT NULL DEFAULT TRUE,
    PRIMARY KEY (code),
    CONSTRAINT ck_acte_tarif CHECK (tarif >= 0)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Rendez-vous (M3)
--  RG-02 : duree par defaut de 30 minutes ; le non-chevauchement pour
--          un meme dentiste est controle par la couche service.
-- ---------------------------------------------------------------------
CREATE TABLE rendez_vous (
    id             INT UNSIGNED NOT NULL AUTO_INCREMENT,
    patient_id     INT UNSIGNED NOT NULL,
    dentiste_id    INT UNSIGNED NOT NULL,
    date_heure     DATETIME     NOT NULL,
    duree_minutes  SMALLINT UNSIGNED NOT NULL DEFAULT 30,
    motif          VARCHAR(255) NOT NULL,
    statut         ENUM('PREVU', 'HONORE', 'ANNULE', 'ABSENT') NOT NULL DEFAULT 'PREVU',
    PRIMARY KEY (id),
    CONSTRAINT fk_rdv_patient  FOREIGN KEY (patient_id)  REFERENCES patient (id),
    CONSTRAINT fk_rdv_dentiste FOREIGN KEY (dentiste_id) REFERENCES utilisateur (id),
    CONSTRAINT ck_rdv_duree CHECK (duree_minutes > 0),
    INDEX idx_rdv_dentiste_date (dentiste_id, date_heure),
    INDEX idx_rdv_patient (patient_id),
    INDEX idx_rdv_date (date_heure)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Consultations (M4, EF-14)
--  Le rendez-vous associe est facultatif ; un rendez-vous ne donne lieu
--  qu'a une seule consultation.
-- ---------------------------------------------------------------------
CREATE TABLE consultation (
    id                 INT UNSIGNED NOT NULL AUTO_INCREMENT,
    patient_id         INT UNSIGNED NOT NULL,
    dentiste_id        INT UNSIGNED NOT NULL,
    rendez_vous_id     INT UNSIGNED NULL,
    date_consultation  DATETIME     NOT NULL,
    observations       TEXT         NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_consultation_patient  FOREIGN KEY (patient_id)     REFERENCES patient (id),
    CONSTRAINT fk_consultation_dentiste FOREIGN KEY (dentiste_id)    REFERENCES utilisateur (id),
    CONSTRAINT fk_consultation_rdv      FOREIGN KEY (rendez_vous_id) REFERENCES rendez_vous (id),
    CONSTRAINT uq_consultation_rdv UNIQUE (rendez_vous_id),
    INDEX idx_consultation_patient (patient_id),
    INDEX idx_consultation_dentiste_date (dentiste_id, date_consultation)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Actes realises pendant une consultation (M4, EF-15)
--  RG-04 : le prix est copie depuis le catalogue au moment de l'acte.
--  La dent suit la numerotation internationale FDI : 11-18, 21-28,
--  31-38, 41-48 (NULL quand l'acte ne concerne pas une dent precise).
-- ---------------------------------------------------------------------
CREATE TABLE acte_realise (
    id               INT UNSIGNED NOT NULL AUTO_INCREMENT,
    consultation_id  INT UNSIGNED NOT NULL,
    acte_code        VARCHAR(10)  NOT NULL,
    dent             TINYINT UNSIGNED NULL,
    prix_applique    DECIMAL(10,2) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_acte_realise_consultation FOREIGN KEY (consultation_id) REFERENCES consultation (id) ON DELETE CASCADE,
    CONSTRAINT fk_acte_realise_acte         FOREIGN KEY (acte_code)       REFERENCES acte (code),
    CONSTRAINT ck_acte_realise_dent CHECK (dent IS NULL OR (dent BETWEEN 11 AND 48 AND MOD(dent, 10) BETWEEN 1 AND 8)),
    CONSTRAINT ck_acte_realise_prix CHECK (prix_applique >= 0),
    INDEX idx_acte_realise_consultation (consultation_id)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Factures (M5)
--  RG-05 : montant_total = somme des prix des actes de la consultation.
--  Une consultation ne donne lieu qu'a une seule facture.
-- ---------------------------------------------------------------------
CREATE TABLE facture (
    id               INT UNSIGNED NOT NULL AUTO_INCREMENT,
    numero           VARCHAR(20)  NOT NULL,
    consultation_id  INT UNSIGNED NOT NULL,
    date_facture     DATE         NOT NULL,
    montant_total    DECIMAL(10,2) NOT NULL,
    statut           ENUM('IMPAYEE', 'PARTIELLE', 'SOLDEE') NOT NULL DEFAULT 'IMPAYEE',
    PRIMARY KEY (id),
    CONSTRAINT uq_facture_numero UNIQUE (numero),
    CONSTRAINT uq_facture_consultation UNIQUE (consultation_id),
    CONSTRAINT fk_facture_consultation FOREIGN KEY (consultation_id) REFERENCES consultation (id),
    CONSTRAINT ck_facture_montant CHECK (montant_total >= 0),
    INDEX idx_facture_statut (statut),
    INDEX idx_facture_date (date_facture)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Paiements (M5)
--  RG-06 : montant strictement positif ; le plafond « reste a payer »
--          est controle par la couche service dans une transaction.
-- ---------------------------------------------------------------------
CREATE TABLE paiement (
    id             INT UNSIGNED NOT NULL AUTO_INCREMENT,
    facture_id     INT UNSIGNED NOT NULL,
    date_paiement  DATETIME     NOT NULL,
    montant        DECIMAL(10,2) NOT NULL,
    mode           ENUM('ESPECES', 'CHEQUE', 'CARTE') NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_paiement_facture FOREIGN KEY (facture_id) REFERENCES facture (id),
    CONSTRAINT ck_paiement_montant CHECK (montant > 0),
    INDEX idx_paiement_facture (facture_id),
    INDEX idx_paiement_date (date_paiement)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Documents medicaux (M6)
-- ---------------------------------------------------------------------
CREATE TABLE ordonnance (
    id               INT UNSIGNED NOT NULL AUTO_INCREMENT,
    consultation_id  INT UNSIGNED NOT NULL,
    date_ordonnance  DATE         NOT NULL,
    contenu          TEXT         NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_ordonnance_consultation FOREIGN KEY (consultation_id) REFERENCES consultation (id),
    INDEX idx_ordonnance_consultation (consultation_id)
) ENGINE = InnoDB;

CREATE TABLE certificat (
    id                 INT UNSIGNED NOT NULL AUTO_INCREMENT,
    consultation_id    INT UNSIGNED NOT NULL,
    date_certificat    DATE         NOT NULL,
    contenu            TEXT         NOT NULL COMMENT 'Motif du certificat',
    duree_repos_jours  SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_certificat_consultation FOREIGN KEY (consultation_id) REFERENCES consultation (id),
    INDEX idx_certificat_consultation (consultation_id)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Compteurs de numerotation (numeros de dossier, numeros de facture)
--  La ligne est verrouillee (SELECT ... FOR UPDATE) dans la transaction
--  qui cree le patient ou la facture : deux postes ne peuvent pas
--  obtenir le meme numero.
-- ---------------------------------------------------------------------
CREATE TABLE sequence_numero (
    cle              VARCHAR(30)  NOT NULL COMMENT 'PATIENT, FACTURE_2026, ...',
    derniere_valeur  INT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (cle)
) ENGINE = InnoDB;

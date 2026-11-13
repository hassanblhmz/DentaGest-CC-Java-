-- =====================================================================
--  DentaGest - jeu de donnees de test
--
--  A executer apres sql/schema.sql :   mysql -u root -p < sql/data.sql
--
--  Le script vide d'abord toutes les tables : il peut etre relance a
--  volonte pour retrouver un jeu de test propre.
--
--  Les dates sont calculees par rapport au jour du chargement
--  (CURDATE()) : il y a donc toujours des rendez-vous « aujourd'hui »,
--  un historique sur les semaines passees et des rendez-vous a venir.
--  Si le chargement a lieu un jour de fermeture, certains rendez-vous
--  tombent ce jour-la : ce n'est qu'un jeu de test.
--
--  Comptes de test (mot de passe en clair -> hache BCrypt stocke) :
--     admin       / admin123      Administrateur
--     dr.alami    / dentiste123   Dentiste
--     dr.bennani  / dentiste123   Dentiste
--     secretaire  / secret123     Secretaire
--     n.fassi     / secret123     Secretaire, compte desactive
-- =====================================================================

USE dentagest;

SET NAMES utf8mb4;

SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE certificat;
TRUNCATE TABLE ordonnance;
TRUNCATE TABLE paiement;
TRUNCATE TABLE facture;
TRUNCATE TABLE acte_realise;
TRUNCATE TABLE consultation;
TRUNCATE TABLE rendez_vous;
TRUNCATE TABLE acte;
TRUNCATE TABLE patient;
TRUNCATE TABLE utilisateur;
TRUNCATE TABLE sequence_numero;
SET FOREIGN_KEY_CHECKS = 1;

SET @auj = CURDATE();

-- ---------------------------------------------------------------------
--  Utilisateurs : 1 administrateur, 2 dentistes, 1 secretaire,
--  plus 1 compte desactive pour tester le refus de connexion.
-- ---------------------------------------------------------------------
INSERT INTO utilisateur (id, login, empreinte_mot_de_passe, profil, nom, prenom, telephone, specialite, actif) VALUES
    (1, 'admin',      '$2a$10$QuVRqxf5C/XiZfjkb2FOR.hzah5UA2d4pUzz7fzKF6jFaePNodqam', 'ADMINISTRATEUR', 'Idrissi', 'Karim',   '0522300100', NULL, TRUE),
    (2, 'dr.alami',   '$2a$10$vOnzjVYKSZ/gAFqPrBYkiO9XZ9u7.MtsEyoVR1lje/9z0JEGC7hme', 'DENTISTE',       'Alami',   'Youssef', '0661100200', 'Omnipratique', TRUE),
    (3, 'dr.bennani', '$2a$10$Rmhx21egS5dXmyQztMY.ROUkug3FGiNITts3wprxktPqYqf8Ut00y', 'DENTISTE',       'Bennani', 'Leila',   '0661100300', 'Chirurgie buccale', TRUE),
    (4, 'secretaire', '$2a$10$/cE8CUj5EQVR3zZi.fB58.c1e/vT5kdugwPZoTOtOjMrOvgnD8GDe', 'SECRETAIRE',     'Tazi',    'Salma',   '0661100400', NULL, TRUE),
    (5, 'n.fassi',    '$2a$10$oItaJhbppLjiTOBokjatG.SJIdqozRjghYn6Ynt7Okq49TaN5EVcy', 'SECRETAIRE',     'Fassi',   'Nawal',   '0661100500', NULL, FALSE);

-- ---------------------------------------------------------------------
--  Catalogue des actes (tarifs en dirhams)
-- ---------------------------------------------------------------------
INSERT INTO acte (code, libelle, tarif, actif) VALUES
    ('CONS', 'Consultation',                           200.00, TRUE),
    ('DET',  'Détartrage',                             400.00, TRUE),
    ('EXT',  'Extraction simple',                      300.00, TRUE),
    ('EXTC', 'Extraction chirurgicale',                800.00, TRUE),
    ('OBT',  'Obturation composite',                   500.00, TRUE),
    ('DEV',  'Dévitalisation (traitement endodontique)', 900.00, TRUE),
    ('RX',   'Radiographie rétro-alvéolaire',          100.00, TRUE),
    ('PANO', 'Radiographie panoramique',               300.00, TRUE),
    ('COUR', 'Couronne céramique',                    2500.00, TRUE),
    ('BLAN', 'Blanchiment dentaire',                  1500.00, TRUE),
    ('SCEL', 'Scellement de sillons',                  250.00, TRUE),
    ('PROT', 'Prothèse amovible partielle',           3500.00, TRUE);

-- ---------------------------------------------------------------------
--  Patients (le n° 10 est archive, le n° 5 est une mineure sans CIN)
-- ---------------------------------------------------------------------
INSERT INTO patient (id, numero_dossier, nom, prenom, cin, date_naissance, sexe, telephone, adresse, antecedents, allergies, archive) VALUES
    (1,  'P-000001', 'El Amrani', 'Fatima Zahra', 'BE123456', '1985-03-14', 'F', '0661234567', '12 rue Ibn Sina, Maârif, Casablanca',        'Diabète de type 2',                    'Pénicilline', FALSE),
    (2,  'P-000002', 'Berrada',   'Omar',         'BK234567', '1978-11-02', 'M', '0662345678', '45 bd Zerktouni, Casablanca',                'Hypertension artérielle',              NULL, FALSE),
    (3,  'P-000003', 'Chraibi',   'Salma',        'BJ345678', '1992-07-25', 'F', '0663456789', '8 rue des Orangers, Oasis, Casablanca',      NULL,                                   'Latex', FALSE),
    (4,  'P-000004', 'Ouazzani',  'Mehdi',        'BH456789', '1969-01-30', 'M', '0664567890', '27 av. Hassan II, Mohammedia',               'Traitement anticoagulant (Sintrom)',   'Aspirine', FALSE),
    (5,  'P-000005', 'Lahlou',    'Yasmine',      NULL,       '2014-05-09', 'F', '0665678901', '3 résidence Al Manar, Bouskoura',            NULL,                                   NULL, FALSE),
    (6,  'P-000006', 'Bennis',    'Karim',        'BE567890', '1988-09-17', 'M', '0666789012', '19 rue Tarik Ibn Ziad, Casablanca',          NULL,                                   NULL, FALSE),
    (7,  'P-000007', 'Tahiri',    'Nadia',        'BL678901', '1975-12-05', 'F', '0667890123', '61 bd Ghandi, Casablanca',                   'Asthme',                               'Anti-inflammatoires (AINS)', FALSE),
    (8,  'P-000008', 'Sqalli',    'Hamza',        'BK789012', '2001-04-21', 'M', '0668901234', '5 rue Al Banafsaj, Sidi Maârouf, Casablanca', NULL,                                  NULL, FALSE),
    (9,  'P-000009', 'Kettani',   'Imane',        'BJ890123', '1996-08-11', 'F', '0669012345', '33 rue Moussa Ibn Noussair, Casablanca',     NULL,                                   NULL, FALSE),
    (10, 'P-000010', 'Naciri',    'Abdelkader',   'B901234',  '1950-06-18', 'M', '0522987654', '14 rue de Fès, Casablanca',                  'Insuffisance cardiaque',               NULL, TRUE);

-- ---------------------------------------------------------------------
--  Rendez-vous : passes (honores, absent, annule), du jour et a venir.
--  Aucun chevauchement pour un meme dentiste (RG-02).
-- ---------------------------------------------------------------------
INSERT INTO rendez_vous (id, patient_id, dentiste_id, date_heure, duree_minutes, motif, statut) VALUES
    -- passes
    (1,  1, 2, TIMESTAMP(@auj - INTERVAL 45 DAY, '09:00:00'), 30, 'Douleur molaire inférieure droite', 'HONORE'),
    (2,  2, 2, TIMESTAMP(@auj - INTERVAL 45 DAY, '10:00:00'), 30, 'Détartrage annuel',                 'HONORE'),
    (3,  3, 3, TIMESTAMP(@auj - INTERVAL 30 DAY, '14:00:00'), 45, 'Carie sur la dent 26',              'HONORE'),
    (4,  4, 3, TIMESTAMP(@auj - INTERVAL 30 DAY, '15:00:00'), 30, 'Contrôle',                          'ABSENT'),
    (5,  5, 2, TIMESTAMP(@auj - INTERVAL 20 DAY, '11:00:00'), 30, 'Scellement de sillons',             'HONORE'),
    (6,  6, 3, TIMESTAMP(@auj - INTERVAL 14 DAY, '09:30:00'), 60, 'Extraction d''une dent de sagesse', 'HONORE'),
    (7,  7, 2, TIMESTAMP(@auj - INTERVAL 7 DAY,  '16:00:00'), 30, 'Blanchiment',                       'ANNULE'),
    (8,  1, 2, TIMESTAMP(@auj - INTERVAL 7 DAY,  '09:00:00'), 45, 'Pose de couronne sur la dent 46',   'HONORE'),
    (9,  2, 3, TIMESTAMP(@auj - INTERVAL 1 DAY,  '10:00:00'), 30, 'Contrôle',                          'HONORE'),
    -- aujourd'hui
    (10, 3, 2, TIMESTAMP(@auj, '09:00:00'), 30, 'Contrôle après obturation',  'PREVU'),
    (11, 9, 2, TIMESTAMP(@auj, '10:00:00'), 30, 'Première consultation',      'PREVU'),
    (12, 4, 2, TIMESTAMP(@auj, '11:30:00'), 30, 'Détartrage',                 'PREVU'),
    (13, 6, 3, TIMESTAMP(@auj, '09:30:00'), 30, 'Contrôle après extraction',  'PREVU'),
    (14, 7, 3, TIMESTAMP(@auj, '15:00:00'), 60, 'Blanchiment',                'PREVU'),
    (15, 8, 3, TIMESTAMP(@auj, '16:30:00'), 30, 'Contrôle',                   'PREVU'),
    -- a venir
    (16, 1, 2, TIMESTAMP(@auj + INTERVAL 1 DAY, '09:00:00'), 30, 'Contrôle de la couronne', 'PREVU'),
    (17, 5, 2, TIMESTAMP(@auj + INTERVAL 2 DAY, '14:00:00'), 30, 'Contrôle semestriel',     'PREVU'),
    (18, 2, 3, TIMESTAMP(@auj + INTERVAL 3 DAY, '10:00:00'), 45, 'Obturation de la dent 36', 'PREVU'),
    (19, 9, 3, TIMESTAMP(@auj + INTERVAL 7 DAY, '11:00:00'), 30, 'Détartrage',              'PREVU');

-- ---------------------------------------------------------------------
--  Consultations (la n° 7 est une urgence sans rendez-vous)
-- ---------------------------------------------------------------------
INSERT INTO consultation (id, patient_id, dentiste_id, rendez_vous_id, date_consultation, observations) VALUES
    (1, 1, 2, 1,    TIMESTAMP(@auj - INTERVAL 45 DAY, '09:00:00'), 'Pulpite sur la 46. Radiographie puis dévitalisation. Couronne à prévoir.'),
    (2, 2, 2, 2,    TIMESTAMP(@auj - INTERVAL 45 DAY, '10:00:00'), 'Détartrage complet. Gencives légèrement inflammatoires, conseils d''hygiène donnés.'),
    (3, 3, 3, 3,    TIMESTAMP(@auj - INTERVAL 30 DAY, '14:00:00'), 'Carie occlusale sur la 26, obturation au composite. Gants sans latex.'),
    (4, 5, 2, 5,    TIMESTAMP(@auj - INTERVAL 20 DAY, '11:00:00'), 'Scellement préventif des sillons des premières molaires supérieures.'),
    (5, 6, 3, 6,    TIMESTAMP(@auj - INTERVAL 14 DAY, '09:30:00'), 'Dent 38 incluse. Extraction chirurgicale sous anesthésie locale, deux points de suture.'),
    (6, 1, 2, 8,    TIMESTAMP(@auj - INTERVAL 7 DAY,  '09:00:00'), 'Pose de la couronne céramique sur la 46. Occlusion vérifiée.'),
    (7, 8, 3, NULL, TIMESTAMP(@auj - INTERVAL 3 DAY,  '17:10:00'), 'Urgence : fracture de l''angle de la 11 après une chute. Reconstitution au composite.'),
    (8, 2, 3, 9,    TIMESTAMP(@auj - INTERVAL 1 DAY,  '10:00:00'), 'Contrôle : rien à signaler. Obturation de la 36 à programmer.');

-- ---------------------------------------------------------------------
--  Actes realises. Le prix applique est fige (RG-04) : la couronne de la
--  consultation 6 a ete facturee 2300 DH, avant le passage du tarif du
--  catalogue a 2500 DH.
-- ---------------------------------------------------------------------
INSERT INTO acte_realise (consultation_id, acte_code, dent, prix_applique) VALUES
    (1, 'CONS', NULL, 200.00),
    (1, 'RX',   46,   100.00),
    (1, 'DEV',  46,   900.00),
    (2, 'DET',  NULL, 400.00),
    (3, 'CONS', NULL, 200.00),
    (3, 'OBT',  26,   500.00),
    (4, 'SCEL', 16,   250.00),
    (4, 'SCEL', 26,   250.00),
    (5, 'PANO', NULL, 300.00),
    (5, 'EXTC', 38,   800.00),
    (6, 'COUR', 46,  2300.00),
    (7, 'CONS', NULL, 200.00),
    (7, 'RX',   11,   100.00),
    (7, 'OBT',  11,   500.00),
    (8, 'CONS', NULL, 200.00);

-- ---------------------------------------------------------------------
--  Factures : une par consultation, montant = somme des actes (RG-05).
--  Le numero definitif (FAC-annee-rang) est calcule juste apres, pour
--  rester correct quelle que soit la date de chargement.
-- ---------------------------------------------------------------------
INSERT INTO facture (id, numero, consultation_id, date_facture, montant_total, statut) VALUES
    (1, 'TMP-1', 1, @auj - INTERVAL 45 DAY, 1200.00, 'SOLDEE'),
    (2, 'TMP-2', 2, @auj - INTERVAL 45 DAY,  400.00, 'SOLDEE'),
    (3, 'TMP-3', 3, @auj - INTERVAL 30 DAY,  700.00, 'PARTIELLE'),
    (4, 'TMP-4', 4, @auj - INTERVAL 20 DAY,  500.00, 'SOLDEE'),
    (5, 'TMP-5', 5, @auj - INTERVAL 14 DAY, 1100.00, 'IMPAYEE'),
    (6, 'TMP-6', 6, @auj - INTERVAL 7 DAY,  2300.00, 'PARTIELLE'),
    (7, 'TMP-7', 7, @auj - INTERVAL 3 DAY,   800.00, 'SOLDEE'),
    (8, 'TMP-8', 8, @auj - INTERVAL 1 DAY,   200.00, 'SOLDEE');

UPDATE facture f
JOIN (
    SELECT id,
           CONCAT('FAC-', YEAR(date_facture), '-',
                  LPAD(ROW_NUMBER() OVER (PARTITION BY YEAR(date_facture) ORDER BY date_facture, id), 4, '0')) AS numero
    FROM facture
) n ON n.id = f.id
SET f.numero = n.numero;

-- ---------------------------------------------------------------------
--  Paiements (RG-06). Facture 1 reglee en deux fois, factures 3 et 6
--  partiellement reglees, facture 5 impayee. Le dernier paiement est
--  date d'aujourd'hui pour alimenter l'etat de caisse du jour.
-- ---------------------------------------------------------------------
INSERT INTO paiement (facture_id, date_paiement, montant, mode) VALUES
    (1, TIMESTAMP(@auj - INTERVAL 45 DAY, '09:40:00'),  600.00, 'ESPECES'),
    (1, TIMESTAMP(@auj - INTERVAL 38 DAY, '10:00:00'),  600.00, 'CARTE'),
    (2, TIMESTAMP(@auj - INTERVAL 45 DAY, '10:35:00'),  400.00, 'CHEQUE'),
    (3, TIMESTAMP(@auj - INTERVAL 30 DAY, '14:50:00'),  300.00, 'ESPECES'),
    (4, TIMESTAMP(@auj - INTERVAL 20 DAY, '11:35:00'),  500.00, 'CARTE'),
    (6, TIMESTAMP(@auj - INTERVAL 7 DAY,  '09:50:00'), 1000.00, 'CHEQUE'),
    (7, TIMESTAMP(@auj - INTERVAL 3 DAY,  '17:45:00'),  800.00, 'ESPECES'),
    (8, TIMESTAMP(@auj - INTERVAL 1 DAY,  '10:30:00'),  200.00, 'ESPECES'),
    (3, TIMESTAMP(@auj, '08:45:00'),                    200.00, 'CARTE');

-- ---------------------------------------------------------------------
--  Documents medicaux
-- ---------------------------------------------------------------------
INSERT INTO ordonnance (consultation_id, date_ordonnance, contenu) VALUES
    (5, @auj - INTERVAL 14 DAY, 'Amoxicilline 1 g : 1 comprimé matin et soir pendant 6 jours.\nParacétamol 1 g : 1 comprimé toutes les 6 heures en cas de douleur, sans dépasser 3 g par jour.\nBain de bouche à la chlorhexidine : 3 fois par jour pendant 7 jours, à partir du lendemain.'),
    (7, @auj - INTERVAL 3 DAY,  'Paracétamol 1 g : 1 comprimé toutes les 6 heures en cas de douleur, pendant 3 jours au maximum.');

INSERT INTO certificat (consultation_id, date_certificat, contenu, duree_repos_jours) VALUES
    (5, @auj - INTERVAL 14 DAY, 'Extraction chirurgicale d''une dent de sagesse incluse.', 2);

-- ---------------------------------------------------------------------
--  Compteurs de numerotation, alignes sur les donnees ci-dessus
-- ---------------------------------------------------------------------
INSERT INTO sequence_numero (cle, derniere_valeur) VALUES ('PATIENT', 10);

INSERT INTO sequence_numero (cle, derniere_valeur)
SELECT CONCAT('FACTURE_', annee), COUNT(*)
FROM (SELECT YEAR(date_facture) AS annee FROM facture) AS factures_par_annee
GROUP BY annee;

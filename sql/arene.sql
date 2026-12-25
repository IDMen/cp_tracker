-- CP Tracker : dates en secondes Unix (UTC)
CREATE TABLE IF NOT EXISTS duels (
    id INT AUTO_INCREMENT PRIMARY KEY,
    utilisateur_id INT NOT NULL,
    handle_joueur VARCHAR(50) NOT NULL,
    handle_adversaire VARCHAR(50) NOT NULL,
    rating_joueur INT, maximum_joueur INT, rang_joueur VARCHAR(64), photo_joueur VARCHAR(512),
    rating_adversaire INT, maximum_adversaire INT, rang_adversaire VARCHAR(64), photo_adversaire VARCHAR(512),
    difficulte_min INT NOT NULL CHECK (difficulte_min BETWEEN 800 AND 3500 AND difficulte_min % 100 = 0),
    difficulte_max INT NOT NULL CHECK (difficulte_max BETWEEN 800 AND 3500 AND difficulte_max % 100 = 0),
    nombre_problemes INT NOT NULL CHECK (nombre_problemes BETWEEN 1 AND 10),
    duree_min INT NOT NULL CHECK (duree_min IN (15,30,45,60,90,120,180)),
    exclure_resolus BOOLEAN NOT NULL,
    statut ENUM('ATTENTE','EN_COURS','VERIFICATION','TERMINE') NOT NULL DEFAULT 'ATTENTE',
    resultat ENUM('VICTOIRE','DEFAITE','EGALITE'),
    abandon BOOLEAN NOT NULL DEFAULT FALSE,
    score_joueur INT NOT NULL DEFAULT 0,
    score_adversaire INT NOT NULL DEFAULT 0,
    penalite_joueur INT NOT NULL DEFAULT 0,
    penalite_adversaire INT NOT NULL DEFAULT 0,
    date_creation BIGINT NOT NULL,
    date_debut BIGINT,
    date_fin_prevue BIGINT,
    date_fin_effective BIGINT,
    revision INT NOT NULL DEFAULT 0,
    utilisateur_actif INT GENERATED ALWAYS AS
        (CASE WHEN statut IN ('EN_COURS','VERIFICATION') THEN utilisateur_id END) STORED,
    UNIQUE KEY unique_duel_actif (utilisateur_actif),
    INDEX (utilisateur_id, statut),
    FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id) ON DELETE CASCADE,
    CHECK (difficulte_min <= difficulte_max),
    CHECK (handle_joueur <> handle_adversaire)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS duel_probleme (
    duel_id INT NOT NULL,
    probleme_id INT NOT NULL,
    lettre CHAR(1) NOT NULL,
    contest_cf INT NOT NULL,
    indice_cf VARCHAR(32) NOT NULL,
    difficulte INT NOT NULL,
    tentatives_joueur INT NOT NULL DEFAULT 0,
    tentatives_adversaire INT NOT NULL DEFAULT 0,
    date_resolution_joueur BIGINT,
    date_resolution_adversaire BIGINT,
    statut_joueur VARCHAR(12) GENERATED ALWAYS AS
        (CASE WHEN date_resolution_joueur IS NOT NULL THEN 'RESOLU'
         WHEN tentatives_joueur>0 THEN 'TENTE' ELSE 'NON_TENTE' END) STORED,
    statut_adversaire VARCHAR(12) GENERATED ALWAYS AS
        (CASE WHEN date_resolution_adversaire IS NOT NULL THEN 'RESOLU'
         WHEN tentatives_adversaire>0 THEN 'TENTE' ELSE 'NON_TENTE' END) STORED,
    PRIMARY KEY (duel_id, lettre),
    UNIQUE (duel_id, probleme_id),
    UNIQUE (duel_id, contest_cf, indice_cf),
    FOREIGN KEY (duel_id) REFERENCES duels(id) ON DELETE CASCADE,
    FOREIGN KEY (probleme_id) REFERENCES problemes(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS duel_soumission (
    duel_id INT NOT NULL,
    lettre CHAR(1) NOT NULL,
    submission_cf_id BIGINT NOT NULL,
    handle VARCHAR(50) NOT NULL,
    verdict VARCHAR(64),
    date_soumission BIGINT NOT NULL,
    PRIMARY KEY (duel_id, submission_cf_id),
    FOREIGN KEY (duel_id, lettre) REFERENCES duel_probleme(duel_id, lettre) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS duel_tag (
    duel_id INT NOT NULL,
    tag_id INT NOT NULL,
    PRIMARY KEY (duel_id, tag_id),
    FOREIGN KEY (duel_id) REFERENCES duels(id) ON DELETE CASCADE,
    FOREIGN KEY (tag_id) REFERENCES tags(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

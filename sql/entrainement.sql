-- Exécuter dans la base CP Tracker. Les dates sont des secondes Unix (UTC).
CREATE TABLE IF NOT EXISTS contests_entrainement (
    id INT AUTO_INCREMENT PRIMARY KEY,
    utilisateur_id INT NOT NULL,
    nom VARCHAR(150) NOT NULL,
    difficulte_min INT NOT NULL CHECK (difficulte_min BETWEEN 800 AND 3500 AND difficulte_min % 100 = 0),
    difficulte_max INT NOT NULL CHECK (difficulte_max BETWEEN 800 AND 3500 AND difficulte_max % 100 = 0),
    nombre_problemes INT NOT NULL CHECK (nombre_problemes BETWEEN 1 AND 15),
    duree_min INT NOT NULL CHECK (duree_min BETWEEN 15 AND 300),
    exclure_resolus BOOLEAN NOT NULL,
    statut ENUM('ATTENTE','EN_COURS','TERMINE','EXPIRE') NOT NULL DEFAULT 'ATTENTE',
    date_creation BIGINT NOT NULL,
    date_debut BIGINT,
    date_fin_prevue BIGINT,
    date_fin_effective BIGINT,
    handle_cf VARCHAR(50),
    a_synchroniser BOOLEAN NOT NULL DEFAULT FALSE,
    revision INT NOT NULL DEFAULT 0,
    utilisateur_actif INT GENERATED ALWAYS AS
        (CASE WHEN statut = 'EN_COURS' THEN utilisateur_id END) STORED,
    UNIQUE KEY unique_actif (utilisateur_actif),
    INDEX (utilisateur_id, statut),
    FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs(id) ON DELETE CASCADE,
    CHECK (difficulte_min <= difficulte_max)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS contest_entrainement_probleme (
    contest_entrainement_id INT NOT NULL,
    probleme_id INT NOT NULL,
    lettre CHAR(1) NOT NULL,
    contest_cf INT NOT NULL,
    indice_cf VARCHAR(32) NOT NULL,
    difficulte INT NOT NULL,
    statut ENUM('NON_TENTE','TENTE','RESOLU') NOT NULL DEFAULT 'NON_TENTE',
    nombre_tentatives INT NOT NULL DEFAULT 0,
    date_resolution BIGINT,
    PRIMARY KEY (contest_entrainement_id, probleme_id),
    UNIQUE (contest_entrainement_id, lettre),
    UNIQUE (contest_entrainement_id, contest_cf, indice_cf),
    FOREIGN KEY (contest_entrainement_id) REFERENCES contests_entrainement(id) ON DELETE CASCADE,
    FOREIGN KEY (probleme_id) REFERENCES problemes(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS contest_entrainement_tag (
    contest_entrainement_id INT NOT NULL,
    tag_id INT NOT NULL,
    PRIMARY KEY (contest_entrainement_id, tag_id),
    FOREIGN KEY (contest_entrainement_id) REFERENCES contests_entrainement(id) ON DELETE CASCADE,
    FOREIGN KEY (tag_id) REFERENCES tags(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

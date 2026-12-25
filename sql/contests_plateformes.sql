-- MariaDB (XAMPP), base cp_tracker sélectionnée
ALTER TABLE contests
    MODIFY nom VARCHAR(512) NOT NULL,
    ADD COLUMN IF NOT EXISTS plateforme VARCHAR(40) NULL,
    ADD COLUMN IF NOT EXISTS id_externe VARCHAR(191) NULL,
    ADD COLUMN IF NOT EXISTS lien VARCHAR(512) NULL,
    ADD UNIQUE INDEX IF NOT EXISTS uq_contest_plateforme (plateforme, id_externe);

UPDATE contests
SET plateforme = 'Codeforces',
    id_externe = CAST(id_codeforces AS CHAR),
    lien = CONCAT('https://codeforces.com/contest/', id_codeforces),
    lieu = 'Codeforces',
    organisateur = COALESCE(NULLIF(organisateur, ''), 'Codeforces')
WHERE type = 'EN_LIGNE' AND id_codeforces IS NOT NULL AND plateforme IS NULL;

-- MariaDB 10.4 (XAMPP). Exécuter sur la base cp_tracker sélectionnée.
ALTER TABLE problemes
    MODIFY plateforme ENUM('Codeforces','CodeChef','AtCoder','CSES','LeetCode') NOT NULL,
    MODIFY code_externe VARCHAR(160) NOT NULL,
    MODIFY titre VARCHAR(512) NOT NULL,
    ADD COLUMN IF NOT EXISTS difficulte_texte VARCHAR(32) NULL,
    DROP CONSTRAINT IF EXISTS CONSTRAINT_1,
    ADD CONSTRAINT CONSTRAINT_1 CHECK (
        difficulte IS NULL OR plateforme IN ('AtCoder','CodeChef')
        OR difficulte BETWEEN 0 AND 4000
    );

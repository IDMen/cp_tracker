UPDATE problemes
SET difficulte = NULL, difficulte_texte = NULL
WHERE plateforme IN ('AtCoder', 'CSES')
  AND (difficulte IS NOT NULL OR difficulte_texte IS NOT NULL);

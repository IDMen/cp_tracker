package model;

import java.util.List;

// Tout ce que l'on reçoit de l'API pour un utilisateur
public class DonneesCodeforces {

    private final String handle;
    private final Integer rating;
    private final Integer ratingMax;
    private final String rang;
    private final List<ChangementRating> historique;
    private final List<Soumission> soumissions;

    public DonneesCodeforces(String handle, Integer rating, Integer ratingMax,
            String rang, List<ChangementRating> historique,
            List<Soumission> soumissions) {
        this.handle = handle;
        this.rating = rating;
        this.ratingMax = ratingMax;
        this.rang = rang;
        this.historique = historique;
        this.soumissions = soumissions;
    }

    public String getHandle() { return handle; }
    public Integer getRating() { return rating; }
    public Integer getRatingMax() { return ratingMax; }
    public String getRang() { return rang; }
    public List<ChangementRating> getHistorique() { return historique; }
    public List<Soumission> getSoumissions() { return soumissions; }
}

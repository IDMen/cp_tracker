package model;

import java.util.List;
import model.ContestEntrainement.Configuration;

public record Duel(int id, int utilisateur, int revision, Profil joueur, Profil adversaire,
        Configuration config, Statut statut, Resultat resultat, boolean abandon,
        long debut, long finPrevue, long fin, Score moi, Score autre, List<DuelProbleme> problemes) {

    public enum Statut {
        ATTENTE("En attente"), EN_COURS("En cours"), VERIFICATION("Vérification"), TERMINE("Terminé");
        private final String texte;
        Statut(String texte) { this.texte = texte; }
        public String toString() { return texte; }
    }

    public enum Resultat {
        VICTOIRE("Victoire"), DEFAITE("Défaite"), EGALITE("Égalité");
        private final String texte;
        Resultat(String texte) { this.texte = texte; }
        public String toString() { return texte; }
    }

    public record Profil(String handle, Integer rating, Integer maximum, String rang, String photo) {}
    public record Score(int points, int penalite) {}

    public boolean attente() { return statut == Statut.ATTENTE; }
    public boolean termine() { return statut == Statut.TERMINE; }
    public boolean actif() { return statut == Statut.EN_COURS; }
    public long restant(long maintenant) { return actif() ? Math.max(0, finPrevue - maintenant) : 0; }
}

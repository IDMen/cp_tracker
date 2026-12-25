package model;

import java.time.LocalDateTime;
import java.time.ZoneId;

// Classe abstraite : un contest est soit en ligne, soit présentiel
public abstract class Contest {
    public static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    protected int id;
    protected String nom;
    protected LocalDateTime debut;
    protected int dureeMin;

    protected Contest(int id, String nom, LocalDateTime debut, int dureeMin) {
        this.id = id;
        this.nom = nom;
        this.debut = debut;
        this.dureeMin = dureeMin;
    }

    public abstract String getTypeAffiche();
    public abstract String getLieuAffiche();
    public abstract String getOrganisateurAffiche();

    public LocalDateTime getFin() {
        return debut.plusMinutes(dureeMin);
    }

    public boolean estTermine() {
        return !getFin().isAfter(LocalDateTime.now(TUNIS));
    }

    // Deux intervalles se chevauchent si chacun commence avant la fin de l'autre
    public boolean chevauche(Contest autre) {
        return debut.isBefore(autre.getFin()) && autre.debut.isBefore(getFin());
    }

    public int getId() { return id; }
    public String getNom() { return nom; }
    public LocalDateTime getDebut() { return debut; }
    public int getDureeMin() { return dureeMin; }
}

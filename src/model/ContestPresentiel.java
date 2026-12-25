package model;

import java.time.LocalDateTime;

public class ContestPresentiel extends Contest {

    private final String lieu;
    private final String organisateur;

    public ContestPresentiel(int id, String nom, LocalDateTime debut,
            int dureeMin, String lieu, String organisateur) {
        super(id, nom, debut, dureeMin);
        this.lieu = lieu;
        this.organisateur = organisateur;
    }

    @Override
    public String getTypeAffiche() { return "Présentiel"; }
    @Override
    public String getLieuAffiche() { return lieu; }
    @Override
    public String getOrganisateurAffiche() { return organisateur; }
}

package model;

import java.time.LocalDateTime;

public class ContestEnLigne extends Contest {

    private final String plateforme;
    private final String idExterne;
    private final String lien;
    private final String organisateur;

    public ContestEnLigne(int id, String nom, LocalDateTime debut,
            int dureeMin, String plateforme, String idExterne, String lien, String organisateur) {
        super(id, nom, debut, dureeMin);
        this.plateforme = plateforme;
        this.idExterne = idExterne;
        this.lien = lien;
        this.organisateur = organisateur;
    }

    public String getPlateforme() { return plateforme; }
    public String getIdExterne() { return idExterne; }
    public String getLien() { return lien; }

    @Override
    public String getTypeAffiche() { return "En ligne"; }
    @Override
    public String getLieuAffiche() { return plateforme; }
    @Override
    public String getOrganisateurAffiche() { return organisateur; }
}

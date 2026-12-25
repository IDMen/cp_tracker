package model;

public enum Statut {
    A_FAIRE("À faire"), EN_COURS("En cours"), RESOLU("Résolu");

    private final String libelle;

    Statut(String libelle) {
        this.libelle = libelle;
    }

    // JComboBox et JTable affichent le résultat de toString()
    @Override
    public String toString() {
        return libelle;
    }
}

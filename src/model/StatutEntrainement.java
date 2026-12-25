package model;

public enum StatutEntrainement {
    ATTENTE("En attente"), EN_COURS("En cours"), TERMINE("Terminé"), EXPIRE("Expiré");

    private final String texte;

    StatutEntrainement(String texte) { this.texte = texte; }

    @Override
    public String toString() { return texte; }
}

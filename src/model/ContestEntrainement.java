package model;

import java.util.Set;

public record ContestEntrainement(int id, int utilisateur, Configuration config,
        StatutEntrainement statut, long creation, long debut, long finPrevue,
        long fin, String handle, int resolus, boolean aSynchroniser, int revision) {

    public record Configuration(String nom, int min, int max, int nombre,
            int duree, Set<String> tags, boolean exclure) {
        public String plage() { return min + "–" + max; }

        public boolean memesCriteres(Configuration c) {
            return min == c.min && max == c.max && nombre == c.nombre
                    && exclure == c.exclure && tags.equals(c.tags);
        }
    }

    public boolean actif() { return statut == StatutEntrainement.EN_COURS; }
    public boolean attente() { return statut == StatutEntrainement.ATTENTE; }
    public double taux() { return 100.0 * resolus / config.nombre(); }
    public long restant(long maintenant) { return Math.max(0, finPrevue - maintenant); }
}

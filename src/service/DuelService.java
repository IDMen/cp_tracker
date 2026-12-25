package service;

import dao.DuelDAO;
import dao.DuelDAO.Tentative;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;
import model.ContestEntrainement.Configuration;
import model.Duel;
import model.Duel.*;
import model.DuelProbleme;
import model.DuelProbleme.Suivi;
import model.Probleme;
import model.Utilisateur;
import service.CodeforcesService.Envoi;

public class DuelService {
    public static final List<Integer> DUREES = List.of(15, 30, 45, 60, 90, 120, 180);
    private final CodeforcesService api;
    private final DuelDAO dao = new DuelDAO();

    public DuelService() { this(new CodeforcesService()); }
    DuelService(CodeforcesService api) { this.api = api; }

    public Set<String> tags() throws IOException, InterruptedException { return api.tags(); }

    public record Participants(Profil joueur, Profil adversaire) {}

    public Participants verifier(Utilisateur u, String adversaire) throws IOException, InterruptedException {
        if (!u.aUnHandle() || u.getHandleCf().isBlank())
            throw new IllegalArgumentException("Associez un handle Codeforces vérifié à votre compte.");
        if (adversaire == null || adversaire.isBlank())
            throw new IllegalArgumentException("Saisissez le handle Codeforces de l’adversaire.");
        if (u.getHandleCf().equalsIgnoreCase(adversaire.trim()))
            throw new IllegalArgumentException("Vous ne pouvez pas vous défier vous-même.");
        return new Participants(api.verifierHandle(u.getHandleCf()).infos(),
                api.verifierHandle(adversaire.trim()).infos());
    }

    public int enregistrer(Utilisateur u, Duel ancien, String handle, Configuration c)
            throws SQLException, IOException, InterruptedException {
        if (ancien != null && (ancien.utilisateur() != u.getId() || !ancien.attente()))
            throw new IllegalArgumentException("Seul un duel en attente peut être modifié.");
        if (c.min() < 800 || c.max() > 3500 || c.min() > c.max() || c.min()%100 != 0 || c.max()%100 != 0)
            throw new IllegalArgumentException("Vérifiez les difficultés minimale et maximale.");
        if (c.nombre() < 1 || c.nombre() > 10 || !DUREES.contains(c.duree()))
            throw new IllegalArgumentException("Vérifiez le nombre de problèmes et la durée.");
        var duo = verifier(u, handle);
        List<Probleme> choix = null;
        if (ancien == null || !ancien.config().memesCriteres(c)
                || !ancien.joueur().handle().equalsIgnoreCase(duo.joueur().handle())
                || !ancien.adversaire().handle().equalsIgnoreCase(duo.adversaire().handle())) {
            List<Envoi> historique = new ArrayList<>();
            if (c.exclure()) {
                historique.addAll(api.envois(duo.joueur().handle(), 0));
                historique.addAll(api.envois(duo.adversaire().handle(), 0));
            }
            var catalogue = api.problemes(c.min(), c.max());
            try {
                choix = EntrainementService.choisir(c, catalogue, historique);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Nombre insuffisant de problèmes disponibles.\n"
                        + "Veuillez modifier les critères du duel.", e);
            }
        }
        return dao.enregistrer(u.getId(), ancien, duo.joueur(), duo.adversaire(), c, choix);
    }

    public List<Duel> liste(int utilisateur) throws SQLException { return dao.liste(utilisateur); }
    public Duel consulter(int utilisateur, int id) throws SQLException { return dao.trouver(utilisateur, id); }

    public Duel demarrer(int utilisateur, Duel duel) throws SQLException {
        dao.demarrer(utilisateur, duel);
        return consulter(utilisateur, duel.id());
    }

    public void supprimer(int utilisateur, int id) throws SQLException { dao.supprimer(utilisateur, id); }

    public record Stats(int total, int victoires, int defaites) {
        public double taux() { return total == 0 ? 0 : 100.0 * victoires / total; }
    }

    public static Stats statistiques(List<Duel> duels) {
        int n = 0, v = 0, p = 0;
        for (var d : duels) {
            if (!d.termine()) continue;
            n++;
            if (d.resultat() == Resultat.VICTOIRE) v++;
            if (d.resultat() == Resultat.DEFAITE) p++;
        }
        return new Stats(n, v, p);
    }

    static Resultat comparer(Score a, Score b) {
        int cmp = Integer.compare(a.points(), b.points());
        if (cmp == 0) cmp = Integer.compare(b.penalite(), a.penalite());
        return cmp > 0 ? Resultat.VICTOIRE : cmp < 0 ? Resultat.DEFAITE : Resultat.EGALITE;
    }

    private static class Bilan {
        int points, penalite;
        long dernier;
        boolean jugement;
        Score score() { return new Score(points, penalite); }

        Suivi calculer(DuelProbleme p, String handle, List<Envoi> liste, long debut, long limite,
                List<Tentative> retenus, Set<Long> vus) {
            int essais = 0, erreurs = 0;
            long ok = 0;
            for (Envoi e : liste) {
                if (e.date() < debut || e.date() > limite || e.concours() != p.concours()
                        || !p.indice().equals(e.indice()) || !vus.add(e.id())) continue;
                if (ok != 0) continue;
                retenus.add(new Tentative(p.lettre(), e.id(), handle, e.verdict(), e.date()));
                essais++;
                if (e.verdict() == null || "TESTING".equals(e.verdict())) {
                    jugement = true;
                } else if ("OK".equals(e.verdict())) {
                    ok = e.date();
                    dernier = Math.max(dernier, ok);
                    points++;
                    penalite += (int)((ok - debut) / 60) + 20 * erreurs;
                } else if (!"COMPILATION_ERROR".equals(e.verdict())) erreurs++;
            }
            return new Suivi(essais, ok);
        }
    }

    private List<Envoi> historique(Profil profil, long debut) throws IOException, InterruptedException {
        return api.envois(profil.handle(), debut, true).stream()
                .sorted(Comparator.comparingLong(Envoi::date).thenComparingLong(Envoi::id)).toList();
    }

    public Duel synchroniser(int utilisateur, int id, boolean abandon)
            throws SQLException, IOException, InterruptedException {
        Duel d = consulter(utilisateur, id);
        if (d.attente() || d.termine()) return d;
        long maintenant = Instant.now().getEpochSecond();
        if (d.actif() && (abandon || maintenant >= d.finPrevue())) {
            dao.clore(d, abandon);
            d = consulter(utilisateur, id);
        }
        long limite = d.actif() ? d.finPrevue() : d.fin();
        var premier = historique(d.joueur(), d.debut());
        var second = historique(d.adversaire(), d.debut());
        if (d.actif() && Instant.now().getEpochSecond() >= limite)
            return synchroniser(utilisateur, id, false);

        Bilan a = new Bilan(), b = new Bilan();
        Set<Long> vus = new HashSet<>();
        List<Tentative> retenus = new ArrayList<>();
        List<DuelProbleme> problemes = new ArrayList<>();
        for (var p : d.problemes()) {
            Suivi moi = a.calculer(p, d.joueur().handle(), premier, d.debut(), limite, retenus, vus);
            Suivi autre = b.calculer(p, d.adversaire().handle(), second, d.debut(), limite, retenus, vus);
            problemes.add(new DuelProbleme(p.lettre(), p.concours(), p.indice(), p.titre(),
                    p.difficulte(), moi, autre));
        }
        boolean complet = a.points == d.config().nombre() && b.points == d.config().nombre();
        long fin = complet && !d.abandon() ? Math.max(a.dernier, b.dernier) : d.fin();
        Statut statut = d.statut();
        Resultat resultat = null;
        if (fin > 0) {
            // Laisser le temps aux dernières soumissions d'apparaître dans user.status.
            if (a.jugement || b.jugement || (complet && d.actif())
                    || (!complet && !d.abandon() && maintenant < fin + 60))
                statut = Statut.VERIFICATION;
            else {
                statut = Statut.TERMINE;
                resultat = d.abandon() ? Resultat.DEFAITE : comparer(a.score(), b.score());
            }
        }
        dao.scores(d, a.score(), b.score(), problemes, retenus, vus, statut, resultat, fin);
        if (complet && d.actif()) return synchroniser(utilisateur, id, false);
        return consulter(utilisateur, id);
    }
}

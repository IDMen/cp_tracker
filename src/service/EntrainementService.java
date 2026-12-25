package service;

import dao.ContestEntrainementDAO;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;
import model.*;
import model.ContestEntrainement.Configuration;
import static model.StatutEntrainement.*;
import service.CodeforcesService.Envoi;

public class EntrainementService {
    public static final String MODIFICATION = "Seuls les contests en attente peuvent être modifiés.";
    public static final String INSUFFISANT =
            "Nombre insuffisant de problèmes disponibles. Modifiez les critères de génération.";
    private final CodeforcesService api;
    private final ContestEntrainementDAO dao = new ContestEntrainementDAO();

    public EntrainementService() { this(new CodeforcesService()); }

    EntrainementService(CodeforcesService api) { this.api = api; }

    public Set<String> tags() throws IOException, InterruptedException {
        return api.tags();
    }

    private String handle(Utilisateur u) {
        if (u.getHandleCf() == null || u.getHandleCf().isBlank())
            throw new IllegalArgumentException("Renseignez votre handle Codeforces dans votre profil.");
        return u.getHandleCf();
    }

    public int enregistrer(Utilisateur u, ContestEntrainement ancien, Configuration config)
            throws SQLException, IOException, InterruptedException {
        if (ancien != null && (!ancien.attente() || ancien.utilisateur() != u.getId()))
            throw new IllegalArgumentException(MODIFICATION);
        if (config.nom().isBlank() || config.nom().length() > 150)
            throw new IllegalArgumentException("Saisissez un nom de 1 à 150 caractères.");
        if (config.min() < 800 || config.max() > 3500 || config.min() > config.max()
                || config.min() % 100 != 0 || config.max() % 100 != 0)
            throw new IllegalArgumentException("Vérifiez les difficultés minimale et maximale.");
        if (config.nombre() < 1 || config.nombre() > 15 || config.duree() < 15 || config.duree() > 300)
            throw new IllegalArgumentException("Vérifiez le nombre de problèmes et la durée.");
        List<Probleme> selection = null;
        if (ancien == null || !config.memesCriteres(ancien.config())) {
            List<Envoi> historique = config.exclure() ? api.envois(handle(u), 0) : List.of();
            selection = choisir(config, api.problemes(config.min(), config.max()), historique);
        }
        return dao.enregistrer(u.getId(), ancien, config, selection);
    }

    static List<Probleme> choisir(Configuration c, List<Probleme> catalogue, List<Envoi> historique) {
        Set<String> codes = new HashSet<>();
        if (c.exclure()) {
            for (Envoi e : historique)
                if ("OK".equals(e.verdict())) codes.add(e.concours() + e.indice());
        }
        Map<Integer, List<Probleme>> niveaux = new TreeMap<>();
        for (Probleme p : catalogue) {
            Integer niveau = p.getDifficulte();
            if (!"Codeforces".equals(p.getPlateforme()) || niveau == null
                    || niveau < c.min() || niveau > c.max()) continue;
            if (!c.tags().isEmpty() && Collections.disjoint(c.tags(), p.getTags())) continue;
            if (codes.add(p.getCode())) niveaux.computeIfAbsent(niveau, k -> new ArrayList<>()).add(p);
        }
        List<Probleme> choix = new ArrayList<>();
        Random hasard = new Random();
        while (choix.size() < c.nombre()) {
            if (niveaux.isEmpty()) throw new IllegalArgumentException(INSUFFISANT);
            // Un niveau aléatoire par tranche, puis un nouveau tour si nécessaire.
            var cles = new ArrayList<>(niveaux.keySet());
            int n = Math.min(cles.size(), c.nombre() - choix.size());
            for (int i = 0; i < n; i++) {
                int position = hasard.nextInt(i * cles.size() / n, (i + 1) * cles.size() / n);
                int niveau = cles.get(position);
                List<Probleme> groupe = niveaux.get(niveau);
                choix.add(groupe.remove(hasard.nextInt(groupe.size())));
                if (groupe.isEmpty()) niveaux.remove(niveau);
            }
        }
        choix.sort(Comparator.comparing(Probleme::getDifficulte));
        return choix;
    }

    public List<ContestEntrainement> liste(int utilisateur) throws SQLException {
        return dao.liste(utilisateur);
    }

    public record Detail(ContestEntrainement contest, List<ProblemeEntrainement> problemes) {}

    public Detail consulter(int utilisateur, int id) throws SQLException {
        var c = dao.trouver(utilisateur, id);
        return new Detail(c, c.attente() ? List.of() : dao.problemes(utilisateur, id));
    }

    public Detail demarrer(Utilisateur u, ContestEntrainement c) throws SQLException {
        handle(u);
        dao.demarrer(u.getId(), c);
        return consulter(u.getId(), c.id());
    }

    public void supprimer(int utilisateur, int id) throws SQLException {
        if (dao.trouver(utilisateur, id).actif())
            throw new IllegalArgumentException("Terminez le contest avant de le supprimer.");
        dao.supprimer(utilisateur, id);
    }

    static boolean correspond(Envoi e, ProblemeEntrainement p, long debut, long fin) {
        return e.concours() == p.concours() && p.indice().equals(e.indice())
                && e.date() >= debut && e.date() <= fin;
    }

    record Bilan(List<ProblemeEntrainement> problemes, boolean enJugement, long dernierOk) {}

    static Bilan calculer(Detail detail, List<Envoi> envois, long limite) {
        List<ProblemeEntrainement> resultats = new ArrayList<>();
        boolean jugement = false;
        long dernier = 0;
        boolean complet = true;
        for (var p : detail.problemes()) {
            int essais = 0;
            long resolution = p.resolution();
            for (Envoi e : envois) {
                if (!correspond(e, p, detail.contest().debut(), limite)) continue;
                essais++;
                if (e.verdict() == null || "TESTING".equals(e.verdict())) jugement = true;
                if ("OK".equals(e.verdict()) && (resolution == 0 || e.date() < resolution))
                    resolution = e.date();
            }
            if (resolution == 0) complet = false;
            dernier = Math.max(dernier, resolution);
            resultats.add(new ProblemeEntrainement(p.id(), p.lettre(), p.concours(), p.indice(),
                    p.titre(), p.difficulte(), p.tags(), Math.max(essais, p.tentatives()), resolution));
        }
        return new Bilan(resultats, jugement, complet ? dernier : 0);
    }

    public Detail synchroniser(int utilisateur, int id, boolean terminer)
            throws SQLException, InterruptedException, IOException {
        Detail detail = consulter(utilisateur, id);
        ContestEntrainement c = detail.contest();
        if (!c.actif() && !c.aSynchroniser()) return detail;
        long maintenant = Instant.now().getEpochSecond();
        if (c.actif() && (terminer || maintenant >= c.finPrevue())) {
            dao.clore(c, maintenant >= c.finPrevue() ? EXPIRE : TERMINE,
                    Math.min(maintenant, c.finPrevue()));
            detail = consulter(utilisateur, id);
            c = detail.contest();
            if (!c.aSynchroniser()) return detail;
        }
        long limite = c.actif() ? c.finPrevue() : c.fin();
        List<Envoi> envois = api.envois(c.handle(), c.debut());
        Bilan bilan = calculer(detail, envois, limite);
        StatutEntrainement statut = c.statut();
        long fin = c.fin();
        if (bilan.dernierOk() > 0) {
            statut = TERMINE;
            fin = bilan.dernierOk();
            bilan = calculer(detail, envois, fin);
        }
        boolean aRevoir = statut != EN_COURS && (bilan.enJugement() || maintenant < fin + 60);
        dao.resultats(c, statut, fin, aRevoir, bilan.problemes());
        return consulter(utilisateur, id);
    }
}

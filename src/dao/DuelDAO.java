package dao;

import java.sql.*;
import java.util.*;
import model.Duel;
import model.DuelProbleme;
import model.Probleme;
import model.ContestEntrainement.Configuration;
import model.Duel.*;
import model.DuelProbleme.Suivi;
import util.DatabaseManager;

public class DuelDAO {
    private interface Operation<T> { T executer(Connection cn) throws SQLException; }

    private <T> T transaction(Operation<T> action) throws SQLException {
        try (Connection cn = DatabaseManager.getConnection()) {
            cn.setAutoCommit(false);
            try {
                T resultat = action.executer(cn);
                cn.commit();
                return resultat;
            } catch (SQLException | RuntimeException e) {
                cn.rollback();
                throw e;
            }
        }
    }

    private void lier(PreparedStatement p, Object... valeurs) throws SQLException {
        for (int i = 0; i < valeurs.length; i++) p.setObject(i + 1, valeurs[i]);
    }

    private int executer(Connection cn, String sql, Object... valeurs) throws SQLException {
        try (var p = cn.prepareStatement(sql)) {
            lier(p, valeurs);
            return p.executeUpdate();
        }
    }

    private void verifier(int n) {
        if (n != 1) throw new IllegalStateException("Duel modifié ou inaccessible. Actualisez la liste.");
    }

    public List<Duel> liste(int utilisateur) throws SQLException {
        return transaction(cn -> lire(cn, utilisateur, null));
    }

    public Duel trouver(int utilisateur, int id) throws SQLException {
        return transaction(cn -> {
            var duels = lire(cn, utilisateur, id);
            verifier(duels.size());
            return duels.getFirst();
        });
    }

    private List<Duel> lire(Connection cn, int utilisateur, Integer id) throws SQLException {
        String sql = """
            SELECT d.*, (SELECT GROUP_CONCAT(t.nom ORDER BY t.nom)
              FROM duel_tag dt JOIN tags t ON t.id=dt.tag_id WHERE dt.duel_id=d.id) tags
            FROM duels d WHERE utilisateur_id=?
            """ + (id == null ? " ORDER BY id DESC" : " AND id=?");
        List<Duel> liste = new ArrayList<>();
        try (var p = cn.prepareStatement(sql)) {
            p.setInt(1, utilisateur);
            if (id != null) p.setInt(2, id);
            try (var r = p.executeQuery()) {
                while (r.next()) {
                    String tags = r.getString("tags");
                    var config = new Configuration("Duel", r.getInt("difficulte_min"),
                            r.getInt("difficulte_max"), r.getInt("nombre_problemes"),
                            r.getInt("duree_min"), tags == null ? Set.of() : new TreeSet<>(List.of(tags.split(","))),
                            r.getBoolean("exclure_resolus"));
                    Statut statut = Statut.valueOf(r.getString("statut"));
                    String resultat = r.getString("resultat");
                    liste.add(new Duel(r.getInt("id"), utilisateur, r.getInt("revision"),
                            profil(r, "joueur"), profil(r, "adversaire"), config, statut,
                            resultat == null ? null : Resultat.valueOf(resultat), r.getBoolean("abandon"),
                            r.getLong("date_debut"), r.getLong("date_fin_prevue"), r.getLong("date_fin_effective"),
                            new Score(r.getInt("score_joueur"), r.getInt("penalite_joueur")),
                            new Score(r.getInt("score_adversaire"), r.getInt("penalite_adversaire")),
                            id == null || statut == Statut.ATTENTE ? List.of() : problemes(cn, id)));
                }
            }
        }
        return liste;
    }

    private Profil profil(ResultSet r, String cote) throws SQLException {
        return new Profil(r.getString("handle_" + cote), ProblemeDAO.entier(r, "rating_" + cote),
                ProblemeDAO.entier(r, "maximum_" + cote), r.getString("rang_" + cote),
                r.getString("photo_" + cote));
    }

    private List<DuelProbleme> problemes(Connection cn, int id) throws SQLException {
        String sql = """
            SELECT dp.*, p.titre FROM duel_probleme dp JOIN problemes p ON p.id=dp.probleme_id
            WHERE duel_id=? ORDER BY lettre
            """;
        List<DuelProbleme> liste = new ArrayList<>();
        try (var p = cn.prepareStatement(sql)) {
            p.setInt(1, id);
            try (var r = p.executeQuery()) {
                while (r.next()) liste.add(new DuelProbleme(r.getString("lettre"),
                        r.getInt("contest_cf"), r.getString("indice_cf"), r.getString("titre"),
                        r.getInt("difficulte"),
                        new Suivi(r.getInt("tentatives_joueur"), r.getLong("date_resolution_joueur")),
                        new Suivi(r.getInt("tentatives_adversaire"), r.getLong("date_resolution_adversaire"))));
            }
        }
        return liste;
    }

    public int enregistrer(int utilisateur, Duel ancien, Profil a, Profil b, Configuration c,
            List<Probleme> selection) throws SQLException {
        return transaction(cn -> {
            String champs = """
                handle_joueur=?,rating_joueur=?,maximum_joueur=?,rang_joueur=?,photo_joueur=?,
                handle_adversaire=?,rating_adversaire=?,maximum_adversaire=?,rang_adversaire=?,photo_adversaire=?,
                difficulte_min=?,difficulte_max=?,nombre_problemes=?,duree_min=?,exclure_resolus=?
                """;
            String sql = ancien == null
                    ? "INSERT INTO duels SET " + champs + ", utilisateur_id=?,date_creation=UNIX_TIMESTAMP()"
                    : "UPDATE duels SET " + champs + ", revision=revision+1 WHERE utilisateur_id=? "
                        + "AND id=? AND revision=? AND statut='ATTENTE'";
            int id;
            try (var p = cn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                lier(p, a.handle(), a.rating(), a.maximum(), a.rang(), a.photo(),
                        b.handle(), b.rating(), b.maximum(), b.rang(), b.photo(),
                        c.min(), c.max(), c.nombre(), c.duree(), c.exclure(), utilisateur);
                if (ancien != null) {
                    p.setInt(17, ancien.id());
                    p.setInt(18, ancien.revision());
                }
                verifier(p.executeUpdate());
                if (ancien == null) {
                    try (var cles = p.getGeneratedKeys()) {
                        cles.next();
                        id = cles.getInt(1);
                    }
                } else id = ancien.id();
            }
            if (selection == null) return id;
            if (selection.size() != c.nombre()) throw new IllegalArgumentException("Liste incomplète.");
            executer(cn, "DELETE FROM duel_tag WHERE duel_id=?", id);
            executer(cn, "DELETE FROM duel_probleme WHERE duel_id=?", id);
            for (String tag : c.tags()) {
                executer(cn, "INSERT INTO tags(nom) VALUES (?) ON DUPLICATE KEY UPDATE id=id", tag);
                verifier(executer(cn, "INSERT INTO duel_tag SELECT ?,id FROM tags WHERE nom=?", id, tag));
            }
            char lettre = 'A';
            for (Probleme pb : selection) {
                Integer pid = ProblemeDAO.trouverId(cn, "Codeforces", pb.getCode());
                if (pid == null) pid = ProblemeDAO.inserer(cn, pb);
                String[] lien = pb.getLien().split("/");
                executer(cn, """
                    INSERT INTO duel_probleme (duel_id,probleme_id,lettre,contest_cf,indice_cf,difficulte)
                    VALUES (?,?,?,?,?,?)
                    """, id, pid, String.valueOf(lettre++), Integer.parseInt(lien[lien.length-2]),
                        lien[lien.length-1], pb.getDifficulte());
            }
            return id;
        });
    }

    public void demarrer(int utilisateur, Duel d) throws SQLException {
        try (var cn = DatabaseManager.getConnection()) {
            verifier(executer(cn, """
                UPDATE duels SET statut='EN_COURS', date_debut=UNIX_TIMESTAMP(),
                  date_fin_prevue=UNIX_TIMESTAMP()+60*duree_min, revision=revision+1
                WHERE utilisateur_id=? AND id=? AND revision=? AND statut='ATTENTE'
                  AND CAST(LOWER(handle_joueur) AS BINARY)=(SELECT LOWER(handle_cf) FROM utilisateurs WHERE id=?)
                """, utilisateur, d.id(), d.revision(), utilisateur));
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062)
                throw new IllegalStateException("Terminez votre duel en cours avant d’en démarrer un autre.");
            throw e;
        }
    }

    public void supprimer(int utilisateur, int id) throws SQLException {
        try (var cn = DatabaseManager.getConnection()) {
            verifier(executer(cn, "DELETE FROM duels WHERE utilisateur_id=? AND id=? "
                    + "AND statut IN ('ATTENTE','TERMINE')", utilisateur, id));
        }
    }

    public void clore(Duel d, boolean abandon) throws SQLException {
        try (var cn = DatabaseManager.getConnection()) {
            verifier(executer(cn, """
                UPDATE duels SET statut='VERIFICATION', revision=revision+1,
                    abandon=(? AND UNIX_TIMESTAMP()<date_fin_prevue),
                    date_fin_effective=LEAST(date_fin_prevue, UNIX_TIMESTAMP())
                WHERE utilisateur_id=? AND id=? AND statut='EN_COURS' AND (? OR UNIX_TIMESTAMP()>=date_fin_prevue)
                """, abandon, d.utilisateur(), d.id(), abandon));
        }
    }

    public record Tentative(String lettre, long id, String handle, String verdict, long date) {}

    public void scores(Duel d, Score a, Score b, List<DuelProbleme> problemes,
            List<Tentative> envois, Set<Long> vus, Statut statut, Resultat resultat, long fin) throws SQLException {
        transaction(cn -> {
            // Refuser une réponse partielle même si de nouveaux envois compensent les absents.
            try (var p = cn.prepareStatement("SELECT submission_cf_id FROM duel_soumission s "
                    + "JOIN duels d ON s.duel_id=d.id WHERE d.id=? AND d.utilisateur_id=? AND date_soumission<=?")) {
                lier(p, d.id(), d.utilisateur(), fin == 0 ? d.finPrevue() : fin);
                try (var r = p.executeQuery()) {
                    while (r.next()) {
                        if (!vus.contains(r.getLong(1)))
                            throw new IllegalStateException("Historique incomplet. Scores conservés.");
                    }
                }
            }
            verifier(executer(cn, """
                UPDATE duels SET score_joueur=?,penalite_joueur=?,score_adversaire=?,penalite_adversaire=?,
                    statut=?, resultat=?, date_fin_effective=?, revision=revision+1
                WHERE utilisateur_id=? AND id=? AND revision=? AND statut IN ('EN_COURS','VERIFICATION')
                """, a.points(), a.penalite(), b.points(), b.penalite(), statut.name(),
                    resultat == null ? null : resultat.name(), fin == 0 ? null : fin,
                    d.utilisateur(), d.id(), d.revision()));
            for (var pb : problemes) {
                executer(cn, """
                    UPDATE duel_probleme SET tentatives_joueur=?,date_resolution_joueur=?,
                       tentatives_adversaire=?,date_resolution_adversaire=? WHERE duel_id=? AND lettre=?
                    """, pb.moi().tentatives(), pb.moi().resolution() == 0 ? null : pb.moi().resolution(),
                        pb.autre().tentatives(), pb.autre().resolution() == 0 ? null : pb.autre().resolution(),
                        d.id(), pb.lettre());
            }
            for (var t : envois) {
                executer(cn, """
                    INSERT INTO duel_soumission (duel_id,lettre,submission_cf_id,handle,verdict,date_soumission)
                    VALUES (?,?,?,?,?,?) ON DUPLICATE KEY UPDATE verdict=VALUES(verdict)
                    """, d.id(), t.lettre(), t.id(), t.handle(), t.verdict(), t.date());
            }
            return null;
        });
    }
}

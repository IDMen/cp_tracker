package dao;

import java.sql.*;
import java.util.*;
import model.*;
import model.ContestEntrainement.Configuration;
import util.DatabaseManager;

public class ContestEntrainementDAO {
    private static final String LECTURE = """
        SELECT c.*,
          (SELECT COUNT(*) FROM contest_entrainement_probleme p
           WHERE p.contest_entrainement_id=c.id AND p.statut='RESOLU') resolus,
          (SELECT GROUP_CONCAT(t.nom ORDER BY t.nom)
           FROM contest_entrainement_tag ct JOIN tags t ON t.id=ct.tag_id
           WHERE ct.contest_entrainement_id=c.id) tags
        FROM contests_entrainement c WHERE utilisateur_id=?
        """;

    public List<ContestEntrainement> liste(int utilisateur) throws SQLException {
        return lire(utilisateur, null);
    }

    public ContestEntrainement trouver(int utilisateur, int id) throws SQLException {
        var liste = lire(utilisateur, id);
        if (liste.isEmpty()) throw new IllegalArgumentException("Contest introuvable.");
        return liste.getFirst();
    }

    private List<ContestEntrainement> lire(int utilisateur, Integer id) throws SQLException {
        var liste = new ArrayList<ContestEntrainement>();
        String sql = LECTURE + (id == null ? " ORDER BY id DESC" : " AND id=?");
        try (Connection cn = DatabaseManager.getConnection();
             PreparedStatement p = cn.prepareStatement(sql)) {
            p.setInt(1, utilisateur);
            if (id != null) p.setInt(2, id);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    String tags = r.getString("tags");
                    Configuration config = new Configuration(r.getString("nom"),
                            r.getInt("difficulte_min"), r.getInt("difficulte_max"),
                            r.getInt("nombre_problemes"), r.getInt("duree_min"),
                            tags == null ? Set.of() : new TreeSet<>(List.of(tags.split(","))),
                            r.getBoolean("exclure_resolus"));
                    liste.add(new ContestEntrainement(r.getInt("id"), utilisateur, config,
                            StatutEntrainement.valueOf(r.getString("statut")),
                            r.getLong("date_creation"), r.getLong("date_debut"),
                            r.getLong("date_fin_prevue"), r.getLong("date_fin_effective"),
                            r.getString("handle_cf"), r.getInt("resolus"),
                            r.getBoolean("a_synchroniser"), r.getInt("revision")));
                }
            }
        }
        return liste;
    }

    public List<ProblemeEntrainement> problemes(int utilisateur, int id) throws SQLException {
        String sql = """
            SELECT ep.*, p.titre,
              (SELECT GROUP_CONCAT(t.nom ORDER BY t.nom SEPARATOR ', ')
               FROM probleme_tag pt JOIN tags t ON t.id=pt.tag_id
               WHERE pt.probleme_id=p.id) tags
            FROM contest_entrainement_probleme ep
            JOIN contests_entrainement c ON c.id=ep.contest_entrainement_id
            JOIN problemes p ON p.id=ep.probleme_id
            WHERE c.utilisateur_id=? AND c.id=? AND c.statut<>'ATTENTE'
            ORDER BY ep.lettre
            """;
        List<ProblemeEntrainement> liste = new ArrayList<>();
        try (Connection cn = DatabaseManager.getConnection();
             PreparedStatement p = cn.prepareStatement(sql)) {
            p.setInt(1, utilisateur);
            p.setInt(2, id);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) liste.add(new ProblemeEntrainement(r.getInt("probleme_id"),
                        r.getString("lettre"), r.getInt("contest_cf"), r.getString("indice_cf"),
                        r.getString("titre"), r.getInt("difficulte"), r.getString("tags"),
                        r.getInt("nombre_tentatives"), r.getLong("date_resolution")));
            }
        }
        return liste;
    }

    private interface Operation { int executer(Connection cn) throws SQLException; }

    private int transaction(Operation operation) throws SQLException {
        try (Connection cn = DatabaseManager.getConnection()) {
            cn.setAutoCommit(false);
            try {
                int id = operation.executer(cn);
                cn.commit();
                return id;
            } catch (SQLException | RuntimeException e) {
                cn.rollback();
                throw e;
            }
        }
    }

    private int executer(Connection cn, String sql, Object... valeurs) throws SQLException {
        try (PreparedStatement p = cn.prepareStatement(sql)) {
            for (int i = 0; i < valeurs.length; i++) p.setObject(i + 1, valeurs[i]);
            return p.executeUpdate();
        }
    }

    private void verifier(int lignes) {
        if (lignes != 1) throw new IllegalStateException("Contest modifié ou inaccessible. Actualisez la liste.");
    }

    public int enregistrer(int utilisateur, ContestEntrainement ancien, Configuration config,
            List<Probleme> nouveaux) throws SQLException {
        return transaction(cn -> {
            String champs = "nom=?, difficulte_min=?, difficulte_max=?, nombre_problemes=?, "
                    + "duree_min=?, exclure_resolus=?";
            String sql = ancien == null
                    ? "INSERT INTO contests_entrainement SET " + champs + ", utilisateur_id=?, date_creation=UNIX_TIMESTAMP()"
                    : "UPDATE contests_entrainement SET " + champs + ", revision=revision+1 "
                    + "WHERE utilisateur_id=? AND id=? AND revision=? AND statut='ATTENTE'";
            int id;
            try (PreparedStatement p = cn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                p.setString(1, config.nom());
                p.setInt(2, config.min());
                p.setInt(3, config.max());
                p.setInt(4, config.nombre());
                p.setInt(5, config.duree());
                p.setBoolean(6, config.exclure());
                p.setInt(7, utilisateur);
                if (ancien != null) {
                    p.setInt(8, ancien.id());
                    p.setInt(9, ancien.revision());
                }
                verifier(p.executeUpdate());
                if (ancien == null) {
                    try (ResultSet cles = p.getGeneratedKeys()) {
                        cles.next();
                        id = cles.getInt(1);
                    }
                } else id = ancien.id();
            }
            if (nouveaux == null) return id;
            if (nouveaux.size() != config.nombre()) throw new IllegalArgumentException("Liste incomplète.");
            executer(cn, "DELETE FROM contest_entrainement_tag WHERE contest_entrainement_id=?", id);
            executer(cn, "DELETE FROM contest_entrainement_probleme WHERE contest_entrainement_id=?", id);
            for (String tag : config.tags()) {
                executer(cn, "INSERT INTO tags(nom) VALUES (?) ON DUPLICATE KEY UPDATE id=id", tag);
                verifier(executer(cn, "INSERT INTO contest_entrainement_tag "
                        + "SELECT ?,id FROM tags WHERE nom=?", id, tag));
            }
            char lettre = 'A';
            for (Probleme pb : nouveaux) {
                Integer pid = ProblemeDAO.trouverId(cn, "Codeforces", pb.getCode());
                if (pid == null) pid = ProblemeDAO.inserer(cn, pb);
                else ProblemeDAO.completer(cn, pid, pb);
                String[] lien = pb.getLien().split("/");
                executer(cn, """
                    INSERT INTO contest_entrainement_probleme
                    (contest_entrainement_id,probleme_id,lettre,contest_cf,indice_cf,difficulte)
                    VALUES (?,?,?,?,?,?)
                    """, id, pid, String.valueOf(lettre++), Integer.parseInt(lien[lien.length-2]),
                        lien[lien.length-1], pb.getDifficulte());
            }
            return id;
        });
    }

    public void demarrer(int utilisateur, ContestEntrainement c) throws SQLException {
        String sql = """
            UPDATE contests_entrainement SET statut='EN_COURS', date_debut=UNIX_TIMESTAMP(),
              date_fin_prevue=UNIX_TIMESTAMP()+60*duree_min, revision=revision+1,
              handle_cf=(SELECT handle_cf FROM utilisateurs WHERE id=?)
            WHERE id=? AND utilisateur_id=? AND statut='ATTENTE' AND revision=?
              AND EXISTS (SELECT 1 FROM utilisateurs WHERE id=? AND TRIM(handle_cf)<>'')
            """;
        try (Connection cn = DatabaseManager.getConnection()) {
            verifier(executer(cn, sql, utilisateur, c.id(), utilisateur, c.revision(), utilisateur));
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) throw new IllegalStateException("Un contest est déjà en cours.");
            throw e;
        }
    }

    public void clore(ContestEntrainement c, StatutEntrainement statut, long fin) throws SQLException {
        try (Connection cn = DatabaseManager.getConnection()) {
            executer(cn, """
                UPDATE contests_entrainement SET statut=?,date_fin_effective=?,a_synchroniser=1,
                  revision=revision+1 WHERE utilisateur_id=? AND id=? AND statut='EN_COURS'
                """, statut.name(), fin, c.utilisateur(), c.id());
        }
    }

    public void resultats(ContestEntrainement c, StatutEntrainement statut, long fin,
            boolean aRevoir, List<ProblemeEntrainement> problemes) throws SQLException {
        transaction(cn -> {
            verifier(executer(cn, """
                UPDATE contests_entrainement SET statut=?,date_fin_effective=?,a_synchroniser=?,
                  revision=revision+1 WHERE utilisateur_id=? AND id=? AND revision=?
                  AND (statut='EN_COURS' OR a_synchroniser=1)
                """, statut.name(), fin == 0 ? null : fin, aRevoir, c.utilisateur(), c.id(), c.revision()));
            for (var pb : problemes) {
                String etat = pb.resolution() > 0 ? "RESOLU" : pb.tentatives() > 0 ? "TENTE" : "NON_TENTE";
                executer(cn, """
                    UPDATE contest_entrainement_probleme SET statut=?, nombre_tentatives=?,date_resolution=?
                    WHERE contest_entrainement_id=? AND probleme_id=?
                    """, etat, pb.tentatives(), pb.resolution() == 0 ? null : pb.resolution(), c.id(), pb.id());
            }
            return c.id();
        });
    }

    public void supprimer(int utilisateur, int id) throws SQLException {
        try (Connection cn = DatabaseManager.getConnection()) {
            verifier(executer(cn, "DELETE FROM contests_entrainement "
                    + "WHERE utilisateur_id=? AND id=? AND statut<>'EN_COURS'", utilisateur, id));
        }
    }
}

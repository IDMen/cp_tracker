package ui;

import dao.ContestDAO;
import java.awt.GridLayout;
import java.awt.event.HierarchyEvent;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import model.*;
import service.ContestService;
import util.Messages;

public class ContestPanel extends Ecran {

    private final ContestDAO dao = new ContestDAO();
    private final ContestService service = new ContestService();
    private final DefaultTableModel mAVenir = Style.modele("Contest", "Type",
            "Date", "Durée (min)", "Lieu", "Organisateur");
    private final EntrainementsPanel entrainements;
    private final JTable tAVenir = Style.tableau(mAVenir);
    private final JButton btnActualiser =
            Style.bouton("Actualiser", Style.GRIS);
    private List<Contest> aVenir = new ArrayList<>();
    private LocalDateTime prochaineFin;

    public ContestPanel(FenetrePrincipale fenetre) {
        super(fenetre, "Contests");
        JButton btnAjouter = Style.bouton("Ajouter un présentiel", Style.BLEU);
        JButton btnModifier = Style.bouton("Modifier", Style.GRIS);
        JButton btnSupprimer = Style.bouton("Supprimer", Style.ROUGE);
        btnActualiser.addActionListener(e -> actualiser());
        Timer horloge = new Timer(1000, e -> verifierFin());
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (isShowing()) horloge.start();
                else horloge.stop();
            }
        });
        btnAjouter.addActionListener(e -> formulaire(null));
        btnModifier.addActionListener(e -> {
            ContestPresentiel c = presentielChoisi();
            if (c != null) formulaire(c);
        });
        btnSupprimer.addActionListener(e -> supprimer());
        entrainements = new EntrainementsPanel(fenetre);
        // Une seule sélection à la fois dans les deux tableaux
        tAVenir.getSelectionModel().addListSelectionListener(e -> {
            if (tAVenir.getSelectedRow() >= 0) entrainements.table.clearSelection();
        });
        entrainements.table.getSelectionModel().addListSelectionListener(e -> {
            if (entrainements.table.getSelectedRow() >= 0) tAVenir.clearSelection();
        });

        JPanel tables = new JPanel(new GridLayout(2, 1, 0, 14));
        tables.setOpaque(false);
        tables.add(Style.carte("À venir", Style.defiler(tAVenir)));
        tables.add(Style.carte("Mes contests d'entraînement", entrainements));
        composer(null, Style.barre(btnActualiser, btnAjouter, btnModifier, btnSupprimer), tables);
    }

    private List<Contest> lire(int id) throws SQLException {
        return dao.trouverAVenir(id, LocalDateTime.now(Contest.TUNIS));
    }

    @Override
    protected void charger() throws SQLException {
        afficher(lire(utilisateur().getId()));
        entrainements.charger();
    }

    private void afficher(List<Contest> prochains) {
        aVenir = prochains;
        prochaineFin = aVenir.stream().map(Contest::getFin).min(LocalDateTime::compareTo).orElse(null);
        mAVenir.setRowCount(0);
        for (Contest c : aVenir) {
            // getTypeAffiche() et getLieuAffiche() dépendent du type réel
            mAVenir.addRow(new Object[]{c.getNom(), c.getTypeAffiche(),
                c.getDebut().format(Style.DATE), c.getDureeMin(),
                c.getLieuAffiche(), c.getOrganisateurAffiche()});
        }
    }

    private void verifierFin() {
        if (prochaineFin == null || !btnActualiser.isEnabled()
                || prochaineFin.isAfter(LocalDateTime.now(Contest.TUNIS))) return;
        prochaineFin = null;
        int id = utilisateur().getId();
        new Tache<>(this, btnActualiser, () -> lire(id), this::afficher).execute();
    }

    private void actualiser() {
        int id = utilisateur().getId();
        record Resultat(ContestService.Bilan bilan, List<Contest> tableaux) {}
        Tache<Resultat> tache = new Tache<>(this, btnActualiser, () -> {
            ContestService.Bilan bilan = service.actualiser();
            dao.importer(bilan.contests());
            return new Resultat(bilan, lire(id));
        }, resultat -> {
            afficher(resultat.tableaux());
            if (resultat.bilan().echecTotal()) Style.erreur(this, resultat.bilan().message());
            else Style.info(this, resultat.bilan().message());
        });
        btnActualiser.setText("Actualisation...");
        tache.execute();
    }

    // c == null : ajout ; sinon modification
    private void formulaire(ContestPresentiel c) {
        JTextField nom = new JTextField(c == null ? "" : c.getNom(), 18);
        JTextField date = new JTextField(
                c == null ? "" : c.getDebut().format(Style.DATE));
        JTextField duree = new JTextField(c == null ? "300" : "" + c.getDureeMin());
        JTextField lieu = new JTextField(c == null ? "" : c.getLieuAffiche());
        JTextField orga = new JTextField(c == null ? "" : c.getOrganisateurAffiche());
        if (!Style.formulaire(this, "Contest présentiel", "Nom", nom,
                "Date (jj/mm/aaaa hh:mm)", date, "Durée en minutes", duree,
                "Lieu", lieu, "Organisateur", orga)) return;
        if (nom.getText().trim().isEmpty() || lieu.getText().trim().isEmpty()
                || orga.getText().trim().isEmpty()) {
            Style.erreur(this, "Nom, lieu et organisateur sont obligatoires.");
            return;
        }
        if (!duree.getText().trim().matches("[1-9]\\d{0,3}")) {
            Style.erreur(this, "La durée doit être un nombre de minutes positif.");
            return;
        }
        try {
            ContestPresentiel n = new ContestPresentiel(
                    c == null ? 0 : c.getId(), nom.getText().trim(),
                    LocalDateTime.parse(date.getText().trim(), Style.DATE),
                    Integer.parseInt(duree.getText().trim()),
                    lieu.getText().trim(), orga.getText().trim());
            int id = utilisateur().getId();
            if (dao.existeChevauchement(id, n)) {             // règle métier
                Style.erreur(this, "Un autre contest présentiel a lieu en même temps.");
                return;
            }
            dao.enregistrer(id, n);
            rafraichir();
        } catch (DateTimeParseException e) {
            Style.erreur(this, "Date invalide. Exemple : 13/02/2027 09:00");
        } catch (SQLException e) {
            Style.erreur(this, Messages.sql(e));
        }
    }

    private void supprimer() {
        ContestPresentiel c = presentielChoisi();
        if (c == null || !Style.confirmer(this, "Supprimer « " + c.getNom()
                + " » et son résultat ?")) return;
        try {
            dao.supprimer(utilisateur().getId(), c.getId());
        } catch (SQLException e) {
            Style.erreur(this, Messages.sql(e));
        }
        rafraichir();
    }

    private ContestPresentiel presentielChoisi() {
        int ligne = tAVenir.getSelectedRow();
        Contest c = ligne < 0 ? null : aVenir.get(ligne);
        if (c instanceof ContestPresentiel) return (ContestPresentiel) c;
        Style.erreur(this, "Sélectionnez un contest présentiel.");
        return null;
    }
}

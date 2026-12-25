package ui;

import dao.ListeDAO;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import model.*;
import service.ImportProblemeService;
import util.Messages;

public class ListePanel extends Ecran {

    private final ListeDAO dao = new ListeDAO();
    private final ImportProblemeService importation = new ImportProblemeService();
    private final DefaultTableModel modele = Style.modele("Problème",
            "Plateforme", "Difficulté", "Tags", "Statut", "Remarque");
    private final JTable table = Style.tableau(modele);
    private final JTextField txtRecherche = new JTextField(16);
    private final JComboBox<Object> cmbStatut = new JComboBox<>(new Object[]{
        "Tous", Statut.A_FAIRE, Statut.EN_COURS, Statut.RESOLU});
    private List<ElementListe> elements = new ArrayList<>();

    public ListePanel(FenetrePrincipale fenetre) {
        super(fenetre, "Ma liste de problèmes");
        JButton btnAjouter = Style.bouton("Ajouter un problème", Style.BLEU);
        JButton btnChercher = Style.bouton("Rechercher", Style.GRIS);
        JButton btnModifier = Style.bouton("Modifier", Style.GRIS);
        JButton btnSupprimer = Style.bouton("Supprimer", Style.ROUGE);
        btnAjouter.addActionListener(e -> ajouter());
        btnModifier.addActionListener(e -> modifier());
        btnSupprimer.addActionListener(e -> supprimer());
        btnChercher.addActionListener(e -> rafraichir());
        txtRecherche.addActionListener(e -> rafraichir());   // touche Entrée
        cmbStatut.addActionListener(e -> rafraichir());
        composer(btnAjouter, Style.barre(
                Style.texte("Titre ou tag", 14, Font.PLAIN, Style.GRIS),
                txtRecherche, cmbStatut, btnChercher, btnModifier, btnSupprimer),
                Style.carte("Problèmes à travailler", Style.defiler(table)));
    }

    @Override
    protected void charger() throws SQLException {
        afficher(dao.rechercher(utilisateur().getId(), txtRecherche.getText().trim(), filtre()));
    }

    private Statut filtre() {
        return cmbStatut.getSelectedItem() instanceof Statut s ? s : null;
    }

    private void afficher(List<ElementListe> liste) {
        elements = liste;
        modele.setRowCount(0);
        for (ElementListe e : elements) {
            Probleme p = e.getProbleme();
            modele.addRow(new Object[]{p.getTitre(), p.getPlateforme(),
                p.getDifficulteAffichee(), p.getTags().isEmpty() ? "-" : String.join(", ", p.getTags()),
                e.getStatut(), e.getRemarque()});
        }
    }

    private void ajouter() {
        JDialog dialogue = new JDialog(fenetre, "Ajouter un problème", true);
        JTextField lien = new JTextField(22), remarque = new JTextField();
        JComboBox<Statut> statut = new JComboBox<>(Statut.values());
        JButton valider = Style.bouton("Ajouter", Style.BLEU);
        JButton annuler = Style.bouton("Annuler", Style.GRIS);
        JLabel attente = Style.texte(" ", 13, Font.PLAIN, Style.GRIS);
        JPanel champs = new JPanel(new GridLayout(3, 2, 10, 10));
        champs.add(new JLabel("Lien du problème :"));
        champs.add(lien);
        champs.add(new JLabel("Remarque :"));
        champs.add(remarque);
        champs.add(new JLabel("Statut :"));
        champs.add(statut);
        JPanel contenu = new JPanel(new BorderLayout(0, 10));
        contenu.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        contenu.add(champs, BorderLayout.NORTH);
        contenu.add(attente, BorderLayout.CENTER);
        contenu.add(Style.barre(valider, annuler), BorderLayout.SOUTH);
        dialogue.setContentPane(contenu);
        dialogue.getRootPane().setDefaultButton(valider);
        dialogue.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        annuler.addActionListener(e -> dialogue.dispose());
        valider.addActionListener(e -> {
            String url = lien.getText().trim(), note = remarque.getText().trim();
            Statut choix = (Statut) statut.getSelectedItem();
            int id = utilisateur().getId();
            String recherche = txtRecherche.getText().trim();
            Statut filtre = filtre();
            dialogue.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            for (Component champ : champs.getComponents()) champ.setEnabled(false);
            annuler.setEnabled(false);
            attente.setText("Récupération des informations du problème...");
            new Tache<>(dialogue, valider, () -> {
                Probleme pb = importation.importer(url);
                dao.ajouter(id, pb, note, choix);
                try {
                    return dao.rechercher(id, recherche, filtre);
                } catch (SQLException lecture) {
                    return null;
                }
            }, liste -> {
                dialogue.dispose();
                if (liste == null) {
                    Style.erreur(ListePanel.this, "Problème ajouté, mais la liste n'a pas pu être actualisée.");
                    return;
                }
                afficher(liste);
                Style.info(ListePanel.this, "Problème ajouté avec succès.");
            }) {
                @Override
                protected void done() {
                    attente.setText(" ");
                    for (Component champ : champs.getComponents()) champ.setEnabled(true);
                    annuler.setEnabled(true);
                    dialogue.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
                    super.done();
                }

                @Override
                protected void echec(Throwable cause) {
                    if (cause instanceof SQLException sql) {
                        Style.erreur(dialogue, Messages.sql(sql, "Ce problème est déjà dans votre liste."));
                    } else {
                        super.echec(cause);
                    }
                }
            }.execute();
        });
        dialogue.pack();
        dialogue.setLocationRelativeTo(this);
        dialogue.setVisible(true);
    }

    private void modifier() {
        ElementListe e = selection();
        if (e == null) return;
        JComboBox<Statut> statut = new JComboBox<>(Statut.values());
        statut.setSelectedItem(e.getStatut());
        JTextField remarque = new JTextField(e.getRemarque(), 18);
        if (!Style.formulaire(this, e.getProbleme().getTitre(),
                "Statut", statut, "Remarque", remarque)) return;
        Statut nouveau = (Statut) statut.getSelectedItem();
        if (!e.peutPasserA(nouveau)) {                        // règle métier
            Style.erreur(this, "Un problème résolu ne peut pas revenir « À faire ».");
            return;
        }
        e.setStatut(nouveau);
        e.setRemarque(remarque.getText().trim());
        try {
            dao.modifier(e);
        } catch (SQLException ex) {
            Style.erreur(this, Messages.sql(ex));
        }
        rafraichir();
    }

    private void supprimer() {
        ElementListe e = selection();
        if (e == null || !Style.confirmer(this, "Retirer « "
                + e.getProbleme().getTitre() + " » de votre liste ?")) return;
        try {
            dao.supprimer(e.getId());
        } catch (SQLException ex) {
            Style.erreur(this, Messages.sql(ex));
        }
        rafraichir();
    }

    private ElementListe selection() {
        int l = table.getSelectedRow();
        if (l < 0) {
            Style.erreur(this, "Sélectionnez d'abord une ligne.");
            return null;
        }
        return elements.get(l);
    }
}

package ui;

import java.awt.*;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;
import model.*;
import service.EntrainementService;
import service.EntrainementService.Detail;
import util.Messages;

class EntrainementsPanel extends JPanel {
    private final FenetrePrincipale parent;
    private final EntrainementService service = new EntrainementService();
    private final DefaultTableModel modele = Style.modele("Nom du contest", "Difficulté",
            "Problèmes", "Durée", "Progression", "Statut");
    final JTable table = Style.tableau(modele);
    private final JButton demarrer = Style.bouton("Démarrer", Style.VERT);
    private final javax.swing.Timer suivi = new javax.swing.Timer(1000, e -> verifier());
    private final Map<Integer, Long> prochain = new HashMap<>();
    private final Map<Integer, SwingWorker<Detail, Void>> enCours = new HashMap<>();
    private List<ContestEntrainement> liste = List.of();
    private FenetreEntrainement fenetre;
    private int lecture;

    EntrainementsPanel(FenetrePrincipale parent) {
        super(new BorderLayout(0, 7));
        this.parent = parent;
        setOpaque(false);
        JButton creer = Style.bouton("Générer un contest", Style.BLEU);
        JButton consulter = Style.bouton("Consulter", Style.GRIS);
        JButton modifier = Style.bouton("Modifier", Style.GRIS);
        JButton supprimer = Style.bouton("Supprimer", Style.ROUGE);
        creer.addActionListener(e -> formulaire(null));
        modifier.addActionListener(e -> {
            var c = selection();
            if (c != null) formulaire(c);
        });
        supprimer.addActionListener(e -> {
            var c = selection();
            if (c == null) return;
            if (c.actif()) {
                Style.erreur(this, "Terminez le contest avant de le supprimer.");
                return;
            }
            if (!Style.confirmer(this, "Voulez-vous vraiment supprimer ce contest d'entraînement et ses résultats ?")) return;
            int utilisateur = parent.getUtilisateur().getId();
            new Tache<>(this, supprimer, () -> {
                service.supprimer(utilisateur, c.id());
                return c.id();
            }, id -> charger()).execute();
        });
        consulter.addActionListener(e -> ouvrir(consulter, false));
        demarrer.addActionListener(e -> ouvrir(demarrer, true));
        table.getSelectionModel().addListSelectionListener(e -> bouton());
        table.getColumnModel().getColumn(0).setPreferredWidth(220);
        table.getColumnModel().getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override protected void setValue(Object valeur) {
                super.setValue(valeur);
                setToolTipText(getText());
            }
        });
        for (int i = 1; i < 6; i++) table.getColumnModel().getColumn(i).setPreferredWidth(100);
        table.getColumnModel().getColumn(5).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean choisi, boolean focus, int ligne, int colonne) {
                super.getTableCellRendererComponent(t, v, choisi, false, ligne, colonne);
                setBackground(Color.WHITE);
                setForeground(switch ((StatutEntrainement) v) {
                    case ATTENTE -> new Color(0xBF6100);
                    case EN_COURS -> Style.BLEU;
                    case TERMINE -> Style.VERT;
                    case EXPIRE -> Style.ROUGE;
                });
                return this;
            }
        });
        add(Style.barre(creer, consulter, modifier, supprimer, demarrer), BorderLayout.NORTH);
        add(Style.defiler(table));
    }

    @Override public void addNotify() {
        super.addNotify();
        suivi.start();
        charger();
    }

    @Override public void removeNotify() {
        suivi.stop();
        super.removeNotify();
    }

    private void formulaire(ContestEntrainement c) {
        if (c != null && !c.attente()) Style.erreur(this, EntrainementService.MODIFICATION);
        else new FormulaireEntrainement(parent, service, c, this::charger).setVisible(true);
    }

    private ContestEntrainement selection() {
        int i = table.getSelectedRow();
        if (i >= 0) return liste.get(i);
        Style.erreur(this, "Sélectionnez un contest d'entraînement.");
        return null;
    }

    private void bouton() {
        if (!demarrer.isEnabled()) return;
        int i = table.getSelectedRow();
        demarrer.setText(i >= 0 && liste.get(i).actif() ? "Reprendre" : "Démarrer");
    }

    void charger() {
        int utilisateur = parent.getUtilisateur().getId();
        int version = ++lecture;
        new SwingWorker<List<ContestEntrainement>, Void>() {
            @Override protected List<ContestEntrainement> doInBackground() throws SQLException {
                return service.liste(utilisateur);
            }
            @Override protected void done() {
                if (version != lecture || !isDisplayable()) return;
                try {
                    var donnees = get();
                    int ligne = table.getSelectedRow();
                    int id = ligne < 0 ? -1 : liste.get(ligne).id();
                    modele.setRowCount(0);
                    liste = donnees;
                    for (var c : liste) {
                        var config = c.config();
                        modele.addRow(new Object[]{config.nom(), config.plage(), config.nombre(),
                            config.duree() + " min", c.resolus() + "/" + config.nombre(), c.statut()});
                        if (c.id() == id) table.setRowSelectionInterval(modele.getRowCount()-1, modele.getRowCount()-1);
                    }
                    bouton();
                    verifier();
                } catch (Exception e) {
                    if (isShowing()) Style.erreur(EntrainementsPanel.this,
                            e.getCause() instanceof SQLException sql ? Messages.sql(sql) : "Chargement impossible.");
                }
            }
        }.execute();
    }

    private void ouvrir(JButton bouton, boolean lancer) {
        var c = selection();
        if (c == null) return;
        boolean debut = lancer && c.attente();
        if (lancer && !debut && !c.actif()) {
            Style.erreur(this, "Ce contest est déjà terminé.");
            return;
        }
        if (debut && !Style.confirmer(this,
                "Voulez-vous démarrer ce contest ? Le chronomètre ne pourra pas être arrêté.")) return;
        var u = parent.getUtilisateur();
        new Tache<>(this, bouton, () -> debut ? service.demarrer(u, c)
                : service.consulter(u.getId(), c.id()), detail -> {
            if (!isDisplayable()) return;
            charger();
            fenetre = new FenetreEntrainement(parent, detail, this::synchroniser);
            fenetre.setVisible(true);
        }).execute();
    }

    private void verifier() {
        long maintenant = Instant.now().getEpochSecond();
        for (var c : liste) {
            if ((c.actif() || c.aSynchroniser()) && maintenant >= prochain.getOrDefault(c.id(), 0L))
                synchroniser(c, false);
        }
    }

    private void synchroniser(ContestEntrainement c, boolean terminer) {
        long maintenant = Instant.now().getEpochSecond();
        boolean echeance = c.actif() && maintenant >= c.finPrevue()
                && prochain.getOrDefault(c.id(), 0L) <= c.finPrevue();
        if (enCours.containsKey(c.id()) && !terminer && !echeance) return;
        long prochaine = c.actif() && c.finPrevue() > maintenant
                ? Math.min(maintenant + 60, c.finPrevue()) : maintenant + 60;
        prochain.put(c.id(), prochaine);
        if (visible(c)) fenetre.patience(true);
        var travail = new SwingWorker<Detail, Void>() {
            private boolean indisponible;
            @Override protected Detail doInBackground() throws Exception {
                try {
                    return service.synchroniser(c.utilisateur(), c.id(), terminer);
                } catch (java.io.IOException e) {
                    indisponible = true;
                    return service.consulter(c.utilisateur(), c.id());
                }
            }

            @Override protected void done() {
                if (!enCours.remove(c.id(), this)) return;
                if (!isDisplayable()) return;
                charger();
                try {
                    Detail detail = get();
                    if (visible(c)) fenetre.afficher(detail, indisponible);
                    else if (c.actif() && !detail.contest().actif())
                        Style.info(parent, FenetreEntrainement.resume(detail));
                } catch (Exception e) {
                    if (visible(c)) fenetre.message("Actualisation impossible. Réessayez.");
                } finally {
                    if (visible(c)) fenetre.patience(false);
                }
            }
        };
        enCours.put(c.id(), travail);
        travail.execute();
    }

    private boolean visible(ContestEntrainement c) {
        return fenetre != null && fenetre.isShowing() && fenetre.id() == c.id();
    }
}

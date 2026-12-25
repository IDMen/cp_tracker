package ui;

import java.awt.*;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import model.Duel;
import service.DuelService;
import util.Messages;
import static ui.AffichageDuel.*;

public class ArenaPanel extends Ecran {
    private final DuelService service = new DuelService();
    private final int compte;
    private final List<Duel> actifs = new ArrayList<>(), passes = new ArrayList<>();
    private final DefaultTableModel cours = Style.modele("Adversaire", "Difficulté", "Problèmes",
            "Mon score", "Score adverse", "Temps restant", "Statut");
    private final DefaultTableModel historique = Style.modele("Adversaire", "Date", "Durée",
            "Mon score", "Score adverse", "Résultat");
    private final JTable table = tableau(cours, 130, 85, 82, 83, 105, 111, 100);
    private final JTable archives = tableau(historique, 150, 162, 96, 95, 105, 110);
    private final JLabel[] valeurs = new JLabel[4];
    private final JButton nouveau = bouton("Nouveau duel", Style.BLEU);
    private final JButton consulter = bouton("Consulter", Style.GRIS);
    private final JButton modifier = bouton("Modifier", Style.GRIS);
    private final JButton supprimer = bouton("Supprimer", Style.ROUGE);
    private final JButton demarrer = bouton("Démarrer", Style.VERT);
    private final JButton actualiser = bouton("Actualiser", Style.GRIS);
    private final JLabel message = Style.texte("", 12, Font.BOLD, ORANGE);
    private final Timer horloge = new Timer(1000, e -> seconde());
    private FenetreDuel session;
    private SwingWorker<?, ?> travail;
    private long prochain;
    private int suivi;
    private String alerte = "";

    public ArenaPanel(FenetrePrincipale parent) {
        super(parent, "Défis 1v1");
        compte = utilisateur().getId();
        String[] titres = {"Duels joués", "Victoires", "Défaites", "Taux de victoire"};
        Color[] couleurs = {Style.NUIT, Style.VERT, Style.ROUGE, Style.BLEU};
        JPanel cartes = new JPanel(new GridLayout(1, 4, 10, 0));
        cartes.setOpaque(false);
        for (int i = 0; i < 4; i++) {
            valeurs[i] = Style.texte("—", 22, Font.BOLD, couleurs[i]);
            cartes.add(Style.carte(titres[i], valeurs[i]));
        }
        JPanel listes = new JPanel(new GridLayout(2, 1, 0, 10));
        listes.setOpaque(false);
        listes.add(Style.carte("Duels en cours et programmés", Style.defiler(table)));
        listes.add(Style.carte("Historique des duels", Style.defiler(archives)));
        JPanel contenu = new JPanel(new BorderLayout(0, 8));
        contenu.setOpaque(false);
        contenu.add(message, BorderLayout.NORTH);
        contenu.add(listes);
        contenu.add(Style.barre(consulter, modifier, supprimer, demarrer), BorderLayout.SOUTH);
        composer(Style.barre(nouveau, actualiser), cartes, contenu);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (table.getSelectedRow() >= 0) archives.clearSelection();
            boutons();
        });
        archives.getSelectionModel().addListSelectionListener(e -> {
            if (archives.getSelectedRow() >= 0) table.clearSelection();
            boutons();
        });
        nouveau.addActionListener(e -> formulaire(null));
        modifier.addActionListener(e -> formulaire(selection()));
        consulter.addActionListener(e -> ouvrir(selection()));
        supprimer.addActionListener(e -> supprimer(selection()));
        demarrer.addActionListener(e -> demarrer(selection()));
        actualiser.addActionListener(e -> {
            prochain = 0;
            charger();
        });
        boutons();
    }

    @Override public void addNotify() {
        super.addNotify();
        horloge.start();
        SwingUtilities.invokeLater(() -> { if (isDisplayable()) charger(); });
    }

    @Override public void removeNotify() {
        horloge.stop();
        if (travail != null) travail.cancel(true);
        super.removeNotify();
    }

    private Duel selection() {
        int i = table.getSelectedRow(), j = archives.getSelectedRow();
        if (i >= 0 && i < actifs.size()) return actifs.get(i);
        return j >= 0 && j < passes.size() ? passes.get(j) : null;
    }

    private void boutons() {
        Duel d = selection();
        boolean libre = travail == null;
        nouveau.setEnabled(libre);
        actualiser.setEnabled(libre);
        consulter.setEnabled(libre && d != null);
        modifier.setEnabled(libre && d != null && d.attente());
        supprimer.setEnabled(libre && d != null && (d.attente() || d.termine()));
        demarrer.setText(d != null && d.actif() ? "Reprendre" : "Démarrer");
        demarrer.setEnabled(libre && d != null && (d.actif() || d.attente() && suivi == 0));
        message.setText(libre ? alerte : "Actualisation en cours…");
        if (session != null && session.isDisplayable() && session.identifiant() == suivi)
            session.etat(!libre, alerte);
    }

    private <T> void executer(Callable<T> action, Consumer<T> suite) {
        if (travail != null) return;
        travail = new SwingWorker<T, Void>() {
            protected T doInBackground() throws Exception { return action.call(); }
            protected void done() {
                if (isCancelled() || !ArenaPanel.this.isDisplayable()) return;
                travail = null;
                boutons();
                try {
                    T valeur = get();
                    suite.accept(valeur);
                } catch (java.util.concurrent.ExecutionException e) {
                    Throwable cause = e.getCause();
                    alerte = cause instanceof SQLException sql ? Messages.sql(sql) : cause.getMessage();
                    if (alerte == null) alerte = "Impossible de charger le duel.";
                    boutons();
                    if (ArenaPanel.this.isShowing()) Style.erreur(ArenaPanel.this, alerte);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        };
        boutons();
        travail.execute();
    }

    private void formulaire(Duel d) {
        new FormulaireDuel(fenetre, service, d, id -> recharger(id)).setVisible(true);
    }

    private void supprimer(Duel d) {
        if (Style.confirmer(this, "Voulez-vous vraiment supprimer ce duel et son historique ?")) {
            executer(() -> {
                service.supprimer(compte, d.id());
                return service.liste(compte);
            }, liste -> {
                if (session != null && session.identifiant() == d.id()) session.dispose();
                remplir(liste, 0);
            });
        }
    }

    private void demarrer(Duel d) {
        if (d.actif()) { ouvrir(d); return; }
        if (!Style.confirmer(this, "Convenez du départ avec votre adversaire et partagez les liens dès le début.\n"
                + "CP Tracker ne vérifie pas son accord.\n\nÊtes-vous sûr de vouloir démarrer le duel ?\n"
                + "Le chronomètre ne pourra pas être arrêté.")) return;
        executer(() -> service.demarrer(compte, d), duel -> {
            afficher(duel);
            prochain = 0;
            recharger(d.id());
        });
    }

    private void ouvrir(Duel d) {
        executer(() -> service.consulter(compte, d.id()), duel -> {
            if (duel.attente()) invitation(duel);
            else {
                afficher(duel);
                if (!duel.termine()) synchroniser(false);
            }
        });
    }

    private void invitation(Duel d) {
        var c = d.config();
        JPanel detail = new JPanel(new BorderLayout(0, 12));
        detail.add(faceAFace(d.joueur(), d.adversaire()), BorderLayout.NORTH);
        JTextArea texte = new JTextArea(invitationTexte(d), 10, 52);
        texte.setEditable(false);
        texte.setLineWrap(true);
        texte.setWrapStyleWord(true);
        texte.setFont(new Font("SansSerif", Font.PLAIN, 14));
        texte.setMargin(new Insets(10, 10, 10, 10));
        detail.add(new JScrollPane(texte));
        JButton copie = Style.bouton("Copier l'invitation", Style.BLEU);
        copie.addActionListener(e -> copier(detail, AffichageDuel.invitation(d)));
        detail.add(Style.barre(copie, new JLabel(c.exclure() ? "Problèmes déjà résolus exclus" : "")), BorderLayout.SOUTH);
        JOptionPane.showMessageDialog(this, detail, "Duel en attente", JOptionPane.PLAIN_MESSAGE);
    }

    private String invitationTexte(Duel d) {
        return AffichageDuel.invitation(d) + "\nTags : " + (d.config().tags().isEmpty()
                ? "Tous les tags" : String.join(", ", d.config().tags()));
    }

    private void afficher(Duel d) {
        if (session != null && session.isDisplayable() && session.identifiant() == d.id()) {
            session.afficher(d);
            session.toFront();
        } else {
            if (session != null) session.dispose();
            session = new FenetreDuel(fenetre, d, this::synchroniser);
            session.setVisible(true);
        }
    }

    @Override protected void charger() {
        recharger(selection() == null ? 0 : selection().id());
    }

    private void recharger(int id) {
        executer(() -> service.liste(compte), liste -> {
            remplir(liste, id);
            if (suivi != 0 && maintenant() >= prochain) synchroniser(false);
        });
    }

    private void remplir(List<Duel> liste, int id) {
        var stats = DuelService.statistiques(liste);
        valeurs[0].setText("" + stats.total());
        valeurs[1].setText("" + stats.victoires());
        valeurs[2].setText("" + stats.defaites());
        valeurs[3].setText(String.format(java.util.Locale.FRANCE, "%.1f %%", stats.taux()));
        cours.setRowCount(0);
        historique.setRowCount(0);
        actifs.clear();
        passes.clear();
        suivi = 0;
        for (Duel d : liste) {
            if (d.termine()) {
                passes.add(d);
                historique.addRow(new Object[]{d.adversaire(), date(d.debut()), chrono(d.fin() - d.debut()),
                        d.moi().points(), d.autre().points(), d.resultat()});
            } else {
                actifs.add(d);
                if (!d.attente()) suivi = d.id();
                cours.addRow(new Object[]{d.adversaire(), d.config().plage(), d.config().nombre(),
                        d.moi().points(), d.autre().points(), d.attente() ? "—" : chrono(d.restant(maintenant())), d.statut()});
            }
            if (d.id() == id) {
                JTable cible = d.termine() ? archives : table;
                int i = cible.getRowCount() - 1;
                cible.setRowSelectionInterval(i, i);
                cible.scrollRectToVisible(cible.getCellRect(i, 0, true));
            }
        }
        if (suivi == 0) alerte = "";
        boutons();
    }

    private long maintenant() { return Instant.now().getEpochSecond(); }

    private void seconde() {
        if (session != null && session.isDisplayable()) session.seconde();
        for (int i = 0; i < actifs.size(); i++) {
            Duel d = actifs.get(i);
            if (!d.actif()) continue;
            long reste = d.restant(maintenant());
            cours.setValueAt(chrono(reste), i, 5);
            if (reste == 0 && dernierEssai < d.finPrevue()) prochain = 0;
        }
        if (suivi != 0 && travail == null && maintenant() >= prochain) synchroniser(false);
    }

    private record MiseAJour(Duel duel, List<Duel> liste, String alerte) {}
    private long dernierEssai;

    private void synchroniser(boolean abandon) {
        int id = suivi;
        if (id == 0 || travail != null) return;
        dernierEssai = maintenant();
        prochain = dernierEssai + 60;
        executer(() -> {
            Duel d;
            String erreur = "";
            try {
                d = service.synchroniser(compte, id, abandon);
            } catch (java.io.IOException | RuntimeException e) {
                d = service.consulter(compte, id);
                erreur = "Synchronisation indisponible • Scores conservés, nouvel essai dans une minute.";
            }
            return new MiseAJour(d, service.liste(compte), erreur);
        }, maj -> {
            Duel d = maj.duel();
            alerte = maj.alerte();
            int choisi = selection() == null ? 0 : selection().id();
            remplir(maj.liste(), choisi);
            if (d.termine()) afficher(d);
            else if (session != null && session.isDisplayable() && session.identifiant() == d.id()) {
                session.afficher(d);
                session.etat(false, alerte);
            }
        });
    }
}

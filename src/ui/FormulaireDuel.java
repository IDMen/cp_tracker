package ui;

import java.awt.*;
import java.text.ParseException;
import java.util.TreeSet;
import java.util.function.IntConsumer;
import javax.swing.*;
import model.ContestEntrainement.Configuration;
import model.Duel;
import model.Utilisateur;
import service.DuelService;

class FormulaireDuel extends JDialog {
    private static final String TOUS = "Tous les tags";
    private final JTextField handle = new JTextField(16);
    private final JComboBox<Integer> min = new JComboBox<>(), max = new JComboBox<>();
    private final JComboBox<String> duree = new JComboBox<>();
    private final JSpinner nombre = new JSpinner(new SpinnerNumberModel(3, 1, 10, 1));
    private final JCheckBox exclure = new JCheckBox("Exclure les problèmes déjà résolus par les deux joueurs", true);
    private final JList<String> tags = new JList<>();
    private final JPanel apercu = new JPanel(new BorderLayout());
    private final JButton verifier = AffichageDuel.bouton("Vérifier", Style.GRIS);
    private final JButton annuler = AffichageDuel.bouton("Annuler", Style.GRIS);
    private final JButton valider;
    private final DuelService service;
    private final Utilisateur utilisateur;
    private final Duel ancien;
    private final IntConsumer suite;

    FormulaireDuel(FenetrePrincipale parent, DuelService service, Duel ancien, IntConsumer suite) {
        super(parent, ancien == null ? "Nouveau duel" : "Modifier le duel", true);
        this.service = service;
        this.utilisateur = parent.getUtilisateur();
        this.ancien = ancien;
        this.suite = suite;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        valider = AffichageDuel.bouton(ancien == null ? "Créer le duel" : "Enregistrer", Style.BLEU);
        for (int i = 800; i <= 3500; i += 100) {
            min.addItem(i);
            max.addItem(i);
        }
        for (int n : DuelService.DUREES) duree.addItem(n + " minutes");
        max.setSelectedItem(1600);
        duree.setSelectedItem("60 minutes");
        exclure.setOpaque(false);
        exclure.setToolTipText("Écarter tout problème résolu par au moins un des deux joueurs.");
        apercu.setOpaque(false);
        apercu.setPreferredSize(new Dimension(600, 90));
        apercu.add(Style.texte("Vérifiez le handle pour comparer les deux profils.", 13, Font.PLAIN, Style.GRIS));
        if (ancien != null) {
            var c = ancien.config();
            handle.setText(ancien.adversaire().handle());
            min.setSelectedItem(c.min());
            max.setSelectedItem(c.max());
            duree.setSelectedItem(c.duree() + " minutes");
            nombre.setValue(c.nombre());
            exclure.setSelected(c.exclure());
            profils(ancien.joueur(), ancien.adversaire());
        }
        handle.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { effacer(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { effacer(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { effacer(); }
            private void effacer() { apercu.removeAll(); apercu.repaint(); }
        });
        JPanel haut = new JPanel(new BorderLayout(0, 8));
        haut.setOpaque(false);
        haut.add(Style.barre(new JLabel("Handle Codeforces de l’adversaire"), handle, verifier), BorderLayout.NORTH);
        haut.add(apercu);
        JPanel champs = new JPanel(new GridLayout(2, 4, 8, 8));
        champs.setOpaque(false);
        champs.add(new JLabel("Difficulté minimale"));
        champs.add(min);
        champs.add(new JLabel("Difficulté maximale"));
        champs.add(max);
        champs.add(new JLabel("Nombre de problèmes"));
        champs.add(nombre);
        champs.add(new JLabel("Durée du duel"));
        champs.add(duree);
        haut.add(champs, BorderLayout.SOUTH);
        JPanel contenu = new JPanel(new BorderLayout(0, 12));
        contenu.setBackground(Style.FOND);
        contenu.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        contenu.add(haut, BorderLayout.NORTH);
        tags.setListData(new String[]{"Chargement des tags…"});
        tags.setEnabled(false);
        tags.setVisibleRowCount(-1);
        tags.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        tags.setFixedCellWidth(198);
        contenu.add(Style.carte("Tags • Ctrl + clic pour en sélectionner plusieurs",
                new JScrollPane(tags)), BorderLayout.CENTER);
        JPanel bas = new JPanel(new BorderLayout(0, 8));
        bas.setOpaque(false);
        bas.add(exclure, BorderLayout.NORTH);
        bas.add(Style.barre(valider, annuler));
        contenu.add(bas, BorderLayout.SOUTH);
        setContentPane(contenu);
        setMinimumSize(new Dimension(680, 500));
        setSize(720, 655);
        setLocationRelativeTo(parent);
        annuler.addActionListener(e -> dispose());
        verifier.addActionListener(e -> verifier());
        valider.addActionListener(e -> enregistrer());
        chargerTags();
    }

    private void profils(Duel.Profil a, Duel.Profil b) {
        apercu.removeAll();
        apercu.add(AffichageDuel.faceAFace(a, b));
        apercu.revalidate();
        apercu.repaint();
    }

    private void chargerTags() {
        valider.setEnabled(false);
        new SwingWorker<java.util.Set<String>, Void>() {
            protected java.util.Set<String> doInBackground() throws Exception { return service.tags(); }
            protected void done() {
                if (!isDisplayable()) return;
                try {
                    var noms = new java.util.ArrayList<>(get());
                    noms.addFirst(TOUS);
                    tags.setListData(noms.toArray(String[]::new));
                    tags.setEnabled(true);
                    if (ancien == null || ancien.config().tags().isEmpty()) tags.setSelectedIndex(0);
                    else for (String tag : ancien.config().tags()) {
                        int i = noms.indexOf(tag);
                        if (i >= 0) tags.addSelectionInterval(i, i);
                    }
                    tags.addListSelectionListener(e -> {
                        if (e.getValueIsAdjusting() || !tags.isSelectedIndex(0) || tags.getMaxSelectionIndex() == 0) return;
                        if (tags.getLeadSelectionIndex() == 0) tags.setSelectedIndex(0);
                        else tags.removeSelectionInterval(0, 0);
                    });
                    valider.setEnabled(verifier.isEnabled());
                } catch (Exception e) {
                    Style.erreur(FormulaireDuel.this, "Impossible de récupérer les tags Codeforces. Réessayez.");
                    dispose();
                }
            }
        }.execute();
    }

    private void verifier() {
        String nom = handle.getText().trim();
        valider.setEnabled(false);
        new Tache<DuelService.Participants>(this, verifier, () -> service.verifier(utilisateur, nom), duo -> {
            valider.setEnabled(tags.isEnabled());
            if (isDisplayable() && nom.equals(handle.getText().trim())) profils(duo.joueur(), duo.adversaire());
        }) {
            protected void echec(Throwable cause) {
                valider.setEnabled(tags.isEnabled());
                if (FormulaireDuel.this.isDisplayable()) super.echec(cause);
            }
        }.execute();
    }

    private void enregistrer() {
        try { nombre.commitEdit(); }
        catch (ParseException e) {
            Style.erreur(this, "Choisissez entre 1 et 10 problèmes.");
            return;
        }
        var choix = new TreeSet<>(tags.getSelectedValuesList());
        choix.remove(TOUS);
        var config = new Configuration("Duel", (int) min.getSelectedItem(), (int) max.getSelectedItem(),
                (int) nombre.getValue(), DuelService.DUREES.get(duree.getSelectedIndex()), choix, exclure.isSelected());
        String nom = handle.getText();
        annuler.setEnabled(false);
        verifier.setEnabled(false);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        new Tache<Integer>(this, valider, () -> service.enregistrer(utilisateur, ancien, nom, config), id -> {
            dispose();
            suite.accept(id);
        }) {
            protected void echec(Throwable cause) {
                annuler.setEnabled(true);
                verifier.setEnabled(true);
                setDefaultCloseOperation(DISPOSE_ON_CLOSE);
                super.echec(cause);
            }
        }.execute();
    }
}

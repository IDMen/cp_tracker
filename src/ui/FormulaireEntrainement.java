package ui;

import java.awt.*;
import java.text.ParseException;
import java.util.*;
import javax.swing.*;
import model.*;
import model.ContestEntrainement.Configuration;
import service.EntrainementService;

class FormulaireEntrainement extends JDialog {
    private final JTextField nom = new JTextField(24);
    private final JComboBox<Integer> min = new JComboBox<>(), max = new JComboBox<>();
    private final JSpinner nombre = new JSpinner(new SpinnerNumberModel(5, 1, 15, 1));
    private final JSpinner duree = new JSpinner(new SpinnerNumberModel(120, 15, 300, 1));
    private final JCheckBox exclure = new JCheckBox("Exclure les problèmes déjà résolus", true);
    private final JCheckBox tous = new JCheckBox("Tous les tags", true);
    private final JPanel tags = new JPanel(new GridLayout(0, 2, 8, 4));
    private final Map<String, JCheckBox> choix = new TreeMap<>();

    FormulaireEntrainement(FenetrePrincipale parent, EntrainementService service,
            ContestEntrainement ancien, Runnable suite) {
        super(parent, ancien == null ? "Générateur de contests d'entraînement"
                : "Modifier le contest d'entraînement", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        for (int i = 800; i <= 3500; i += 100) {
            min.addItem(i);
            max.addItem(i);
        }
        Configuration initial = ancien == null
                ? new Configuration("", 800, 1500, 5, 120, Set.of(), true) : ancien.config();
        nom.setText(initial.nom());
        min.setSelectedItem(initial.min());
        max.setSelectedItem(initial.max());
        nombre.setValue(initial.nombre());
        duree.setValue(initial.duree());
        for (JSpinner champ : new JSpinner[]{nombre, duree}) {
            var editeur = (JSpinner.DefaultEditor) champ.getEditor();
            editeur.getTextField().setFocusLostBehavior(JFormattedTextField.PERSIST);
        }
        exclure.setSelected(initial.exclure());
        tous.setSelected(initial.tags().isEmpty());
        tous.addActionListener(e -> choix.values().forEach(b -> b.setEnabled(!tous.isSelected())));
        JPanel champs = new JPanel(new GridLayout(0, 2, 10, 9));
        champs.setOpaque(false);
        ligne(champs, "Nom du contest *", nom);
        ligne(champs, "Difficulté minimale", min);
        ligne(champs, "Difficulté maximale", max);
        ligne(champs, "Nombre de problèmes", nombre);
        ligne(champs, "Durée en minutes", duree);
        JPanel centre = new JPanel(new BorderLayout(0, 8));
        centre.setOpaque(false);
        centre.add(champs, BorderLayout.NORTH);
        tags.setBackground(Color.WHITE);
        tous.setOpaque(false);
        exclure.setOpaque(false);
        JPanel liste = new JPanel(new BorderLayout(0, 5));
        liste.setOpaque(false);
        liste.add(tous, BorderLayout.NORTH);
        JScrollPane defilement = new JScrollPane(tags);
        defilement.setPreferredSize(new Dimension(540, 180));
        defilement.getVerticalScrollBar().setUnitIncrement(26);
        liste.add(defilement);
        liste.add(exclure, BorderLayout.SOUTH);
        centre.add(liste);
        JButton valider = Style.bouton(ancien == null ? "Générer" : "Enregistrer", Style.BLEU);
        JButton annuler = Style.bouton("Annuler", Style.GRIS);
        annuler.addActionListener(e -> dispose());
        valider.addActionListener(e -> {
            try {
                nombre.commitEdit();
                duree.commitEdit();
            } catch (ParseException erreur) {
                Style.erreur(this, "Vérifiez le nombre de problèmes et la durée.");
                return;
            }
            Set<String> selection = new TreeSet<>();
            if (!tous.isSelected()) {
                choix.forEach((tag, b) -> { if (b.isSelected()) selection.add(tag); });
                if (selection.isEmpty()) {
                    Style.erreur(this, "Sélectionnez au moins un tag ou cochez « Tous les tags ».");
                    return;
                }
            }
            Configuration config = new Configuration(nom.getText().strip(), (int) min.getSelectedItem(),
                    (int) max.getSelectedItem(), (int) nombre.getValue(), (int) duree.getValue(),
                    selection, exclure.isSelected());
            Utilisateur utilisateur = parent.getUtilisateur();
            annuler.setEnabled(false);
            setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
            new Tache<Integer>(this, valider, () -> service.enregistrer(utilisateur, ancien, config),
                    id -> { dispose(); suite.run(); }) {
                @Override protected void echec(Throwable cause) {
                    annuler.setEnabled(true);
                    setDefaultCloseOperation(DISPOSE_ON_CLOSE);
                    super.echec(cause);
                }
            }.execute();
        });
        JButton charger = Style.bouton("Actualiser les tags", Style.GRIS);
        charger.addActionListener(e -> new Tache<Set<String>>(this, charger, service::tags,
                noms -> ajouterTags(noms, initial.tags())) {
            @Override protected void echec(Throwable cause) {
                if (isDisplayable()) charger.setText("Réessayer les tags");
            }
        }.execute());
        ajouterTags(initial.tags(), initial.tags());
        centre.add(Style.barre(charger, valider, annuler), BorderLayout.SOUTH);
        add(Style.carte("Critères de génération", centre));
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(parent);
        charger.doClick(0);
    }

    private void ligne(JPanel panneau, String titre, JComponent champ) {
        panneau.add(Style.texte(titre, 13, Font.PLAIN, Style.NUIT));
        panneau.add(champ);
    }

    private void ajouterTags(Set<String> noms, Set<String> selection) {
        for (String tag : noms) {
            if (choix.containsKey(tag)) continue;
            JCheckBox b = new JCheckBox(tag, selection.contains(tag));
            b.setOpaque(false);
            b.setEnabled(!tous.isSelected());
            choix.put(tag, b);
        }
        tags.removeAll();
        choix.values().forEach(tags::add);
        tags.revalidate();
        tags.repaint();
    }
}

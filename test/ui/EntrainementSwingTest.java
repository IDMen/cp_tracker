package ui;

import dao.ContestEntrainementDAO;
import java.awt.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.*;
import model.*;
import service.EntrainementService;

public class EntrainementSwingTest {
    public static void verifier(Utilisateur joueur, EntrainementService.Detail attente,
            EntrainementService.Detail actif) throws Exception {
        AtomicReference<FenetrePrincipale> cadre = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                FenetrePrincipale f = new FenetrePrincipale(joueur);
                cadre.set(f);
                f.ouvrir("Contests");
                f.pack();
                f.setSize(1000, 620);
                f.validate();
                var configuration = new FenetreEntrainement(f, attente, (c, b) -> {});
                if (trouver(configuration, JTable.class) != null) throw new AssertionError();
                configuration.dispose();
                var session = new FenetreEntrainement(f, actif, (c, b) -> {});
                session.pack();
                JTable table = trouver(session, JTable.class);
                if (table.getRowCount() != actif.problemes().size()
                        || !table.isCellEditable(0, 5)
                        || trouver(session, JProgressBar.class).getMaximum() != table.getRowCount())
                    throw new AssertionError();
                session.dispose();
            });
            var dao = new ContestEntrainementDAO();
            var c = actif.contest();
            long limite = System.currentTimeMillis() + 90000;
            while (dao.trouver(joueur.getId(), c.id()).revision() < c.revision() + 2) {
                if (System.currentTimeMillis() >= limite) throw new AssertionError("Actualisation automatique");
                Thread.sleep(500);
            }
            SwingUtilities.invokeAndWait(() -> {
                var panel = trouver(cadre.get(), EntrainementsPanel.class);
                for (int i = 0; i < panel.table.getRowCount(); i++) {
                    if (panel.table.getValueAt(i, 5) == StatutEntrainement.EN_COURS) {
                        panel.table.setRowSelectionInterval(i, i);
                        for (var composant : panel.getComponents()) {
                            if (composant instanceof JPanel barre) {
                                for (var b : barre.getComponents())
                                    if (b instanceof JButton bouton && "Reprendre".equals(bouton.getText())) return;
                            }
                        }
                    }
                }
                throw new AssertionError("Bouton Reprendre");
            });
            System.out.println("OK Swing, confidentialité, progression, reprise et deux actualisations automatiques");
        } finally {
            SwingUtilities.invokeAndWait(() -> { if (cadre.get() != null) cadre.get().dispose(); });
        }
    }

    private static <T> T trouver(Container parent, Class<T> type) {
        for (Component c : parent.getComponents()) {
            if (type.isInstance(c)) return type.cast(c);
            if (c instanceof Container contenu) {
                T enfant = trouver(contenu, type);
                if (enfant != null) return enfant;
            }
        }
        return null;
    }
}

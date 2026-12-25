package ui;

import java.awt.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.*;
import model.Duel;
import model.Utilisateur;
import service.DuelService;

public class DuelSwingTest {
    public static void verifier(Utilisateur u, Duel attente, Duel d) throws Exception {
        AtomicReference<FenetrePrincipale> cadre = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                FenetrePrincipale f = new FenetrePrincipale(u);
                cadre.set(f);
                f.ouvrir("Défis 1v1");
                f.pack();
                f.setSize(1000,620);
                f.validate();
                if (AffichageDuel.invitation(attente).contains("problemset")) throw new AssertionError();
                var session = new FenetreDuel(f, d, abandon -> {});
                session.pack();
                session.setSize(820,530);
                session.validate();
                JTable t = trouver(session, JTable.class);
                if (t.getRowCount() != d.problemes().size() || !t.isCellEditable(0,5)
                        || !AffichageDuel.liens(d).contains(d.problemes().getFirst().lien())
                        || !AffichageDuel.liens(d).contains(AffichageDuel.date(d.finPrevue())))
                    throw new AssertionError();
                verifierLargeurs(t);
                session.dispose();
            });
            var service = new DuelService();
            long limite = System.currentTimeMillis() + 95000;
            while (service.consulter(u.getId(),d.id()).revision() < d.revision()+2) {
                if (System.currentTimeMillis() > limite) throw new AssertionError("Suivi automatique");
                Thread.sleep(500);
            }
            SwingUtilities.invokeAndWait(() -> {
                var panel = trouver(cadre.get(), ArenaPanel.class);
                JTable t = trouver(panel, JTable.class);
                verifierLargeurs(t);
                t.setRowSelectionInterval(0,0);
                if (!reprendre(panel)) throw new AssertionError("Reprendre");
            });
            System.out.println("OK Swing, liens, reprise et deux synchronisations automatiques");
        } finally {
            SwingUtilities.invokeAndWait(() -> { if (cadre.get() != null) cadre.get().dispose(); });
        }
    }

    private static void verifierLargeurs(JTable t) {
        var h = t.getTableHeader();
        for (int i=0; i<t.getColumnCount(); i++) {
            int min = h.getFontMetrics(h.getFont()).stringWidth(t.getColumnName(i));
            if (t.getColumnModel().getColumn(i).getWidth() < min + 2)
                throw new AssertionError(t.getColumnName(i));
        }
    }

    private static boolean reprendre(Container c) {
        for (Component enfant : c.getComponents()) {
            if (enfant instanceof JButton b && "Reprendre".equals(b.getText())) return true;
            if (enfant instanceof Container p && reprendre(p)) return true;
        }
        return false;
    }

    private static <T> T trouver(Container c, Class<T> type) {
        for (Component enfant : c.getComponents()) {
            if (type.isInstance(enfant)) return type.cast(enfant);
            if (enfant instanceof Container p) {
                T resultat = trouver(p, type);
                if (resultat != null) return resultat;
            }
        }
        return null;
    }
}

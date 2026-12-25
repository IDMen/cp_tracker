package ui;

import java.awt.*;
import java.awt.geom.*;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import javax.swing.JPanel;
import model.ChangementRating;
import model.Soumission;

// Graphiques dessinés avec paintComponent, sans bibliothèque
public class Graphiques {

    private Graphiques() { }

    abstract static class Dessin extends JPanel {
        Dessin() { setBackground(Color.WHITE); }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
            if (estVide()) {
                g2.setColor(Style.GRIS);
                g2.drawString("Pas encore de données.", 4, 20);
            } else {
                dessiner(g2, getWidth(), getHeight());
            }
            g2.dispose();
        }

        abstract boolean estVide();
        abstract void dessiner(Graphics2D g, int w, int h);
    }

    // ==================== COURBE DU RATING ====================
    static class Courbe extends Dessin {
        private List<ChangementRating> points = new ArrayList<>();

        void setPoints(List<ChangementRating> points) {
            this.points = points;
            repaint();
        }

        boolean estVide() { return points.isEmpty(); }

        void dessiner(Graphics2D g, int w, int h) {
            int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
            for (ChangementRating c : points) {
                min = Math.min(min, c.getNouveau());
                max = Math.max(max, c.getNouveau());
            }
            min = Math.floorDiv(min, 100) * 100;
            max = (Math.floorDiv(max, 100) + 1) * 100;
            int pasGrille = Math.max(100, (max - min) / 500 * 100);
            int x0 = 40, haut = 14, bas = h - 12;
            for (int r = min; r <= max; r += pasGrille) {
                int y = bas - (r - min) * (bas - haut) / (max - min);
                g.setColor(Style.LIGNE);
                g.drawLine(x0, y, w - 8, y);
                g.setColor(Style.GRIS);
                g.drawString("" + r, 0, y + 4);
            }
            double pas = (w - x0 - 24) / (double) Math.max(1, points.size() - 1);
            int rayon = points.size() > 60 ? 1 : 4;
            Path2D ligne = new Path2D.Double();
            g.setColor(Style.BLEU);
            for (int i = 0; i < points.size(); i++) {
                double x = x0 + 8 + i * pas;
                double y = bas - (points.get(i).getNouveau() - min)
                        * (double) (bas - haut) / (max - min);
                if (i == 0) ligne.moveTo(x, y); else ligne.lineTo(x, y);
                g.fill(new Ellipse2D.Double(x - rayon, y - rayon,
                        2 * rayon, 2 * rayon));
            }
            g.setStroke(new BasicStroke(2.5f));
            g.draw(ligne);
        }
    }

    // ==================== BARRES ====================
    static class Barres extends Dessin {
        private final boolean horizontal;
        private Map<String, Integer> valeurs = new LinkedHashMap<>();

        Barres(boolean horizontal) { this.horizontal = horizontal; }

        // On affiche au maximum 8 barres
        void setValeurs(Map<String, Integer> toutes) {
            valeurs = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> e : toutes.entrySet()) {
                if (valeurs.size() == 8) break;
                valeurs.put(e.getKey(), e.getValue());
            }
            repaint();
        }

        boolean estVide() { return valeurs.isEmpty(); }

        void dessiner(Graphics2D g, int w, int h) {
            int max = Collections.max(valeurs.values()), i = 0;
            int n = Math.max(4, valeurs.size());
            FontMetrics fm = g.getFontMetrics();
            for (Map.Entry<String, Integer> e : valeurs.entrySet()) {
                String nom = e.getKey(), v = "" + e.getValue();
                if (horizontal) {
                    int pas = h / n, y = i * pas, ep = pas * 6 / 10;
                    int l = (w - 175) * e.getValue() / max;
                    g.setColor(Style.GRIS);
                    g.drawString(nom, 0, y + pas / 2 + 4);
                    g.setColor(Style.BLEU);
                    g.fillRect(135, y + (pas - ep) / 2, l, ep);
                    g.setColor(Style.NUIT);
                    g.drawString(v, 141 + l, y + pas / 2 + 4);
                } else {
                    int pas = w / n, l = pas * 6 / 10, x = i * pas + (pas - l) / 2;
                    int ht = (h - 38) * e.getValue() / max;
                    g.setColor(Style.BLEU);
                    g.fillRect(x, h - 20 - ht, l, ht);
                    g.setColor(Style.NUIT);
                    g.drawString(v, x + (l - fm.stringWidth(v)) / 2, h - 24 - ht);
                    g.setColor(Style.GRIS);
                    g.drawString(nom, x + (l - fm.stringWidth(nom)) / 2, h - 5);
                }
                i++;
            }
        }
    }

    // ==================== CALENDRIER D'ACTIVITÉ ====================
    static class Calendrier extends Dessin {
        private static final int SEMAINES = 26;
        private Map<String, Integer> parJour = new HashMap<>();

        void setParJour(Map<String, Integer> parJour) {
            this.parJour = parJour;
            repaint();
        }

        boolean estVide() { return false; }

        void dessiner(Graphics2D g, int w, int h) {
            Color[] tons = {new Color(0xE8ECF3), new Color(0xB5D0FB),
                new Color(0x6CA3F5), Style.BLEU};
            int c = Math.max(3, Math.min(w / SEMAINES, h / 7));
            LocalDate lundi = LocalDate.now()
                    .minusDays(LocalDate.now().getDayOfWeek().getValue() - 1)
                    .minusWeeks(SEMAINES - 1);
            for (int i = 0; i < SEMAINES * 7; i++) {
                LocalDate jour = lundi.plusDays(i);
                if (jour.isAfter(LocalDate.now())) break;
                // 1 soumission : clair ; 2 à 4 : moyen ; 5 et plus : foncé
                int n = parJour.getOrDefault(jour.toString(), 0);
                g.setColor(tons[n == 0 ? 0 : n == 1 ? 1 : n < 5 ? 2 : 3]);
                g.fillRect(i / 7 * c, i % 7 * c, c - 2, c - 2);
            }
        }
    }

    // ==================== VERDICTS ====================
    static class Verdicts extends Dessin {
        private static final Color[] COULEURS =
            {Style.VERT, Style.ROUGE, Style.JAUNE, new Color(0x8791A5)};
        private final int[] n = new int[4];

        void setVerdicts(Map<String, Integer> verdicts) {
            Arrays.fill(n, 0);
            verdicts.forEach((v, nb) -> {
                switch (v) {
                    case "OK": n[0] += nb; break;
                    case "WRONG_ANSWER": n[1] += nb; break;
                    case "TIME_LIMIT_EXCEEDED": n[2] += nb; break;
                    default: n[3] += nb;
                }
            });
            repaint();
        }

        boolean estVide() { return n[0] + n[1] + n[2] + n[3] == 0; }

        void dessiner(Graphics2D g, int w, int h) {
            String[] noms = {Soumission.verdictLisible("OK"), "Wrong Answer",
                "Time Limit", "Autres"};
            int total = n[0] + n[1] + n[2] + n[3], x = 0;
            for (int i = 0; i < 4; i++) {
                int l = (int) ((long) w * n[i] / total);
                g.setColor(COULEURS[i]);
                if (l > 2) g.fillRect(x, 4, l - 2, 22);
                x += l;
                int lx = (i % 2) * w / 2, ly = 46 + (i / 2) * 18;
                g.fillRect(lx, ly - 9, 10, 10);
                g.setColor(Style.NUIT);
                g.drawString(noms[i] + " : " + n[i], lx + 16, ly);
            }
        }
    }
}

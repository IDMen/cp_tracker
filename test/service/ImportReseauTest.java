package service;

import java.io.IOException;
import model.Probleme;

public class ImportReseauTest {
    public static void main(String[] args) throws Exception {
        var service = new ImportProblemeService();
        String[][] exemples = {
            {"https://codeforces.com/problemset/problem/4/A", "Watermelon"},
            {"https://www.codechef.com/problems/FLOW001", "Add Two Numbers"},
            {"https://leetcode.com/problems/two-sum/", "Two Sum"},
            {"https://atcoder.jp/contests/abc100/tasks/abc100_a", "Happy Birthday!"},
            {"https://cses.fi/problemset/task/1068/", "Weird Algorithm"},
            {"https://www.codechef.com/ABCS2014/problems/ABA14A", "Help Ram"}
        };
        int erreurs = 0;
        for (String[] exemple : exemples) {
            try {
                Probleme p = service.importer(exemple[0]);
                System.out.println(p.getPlateforme() + " " + p.getCode() + " " + p.getTitre()
                        + " " + p.getDifficulteAffichee() + " " + p.getTags());
                if (!exemple[1].equals(p.getTitre())) erreurs++;
            } catch (Exception e) {
                erreurs++;
                System.out.println(exemple[0]);
                e.printStackTrace();
            }
        }
        if (erreurs > 0) throw new AssertionError(erreurs);
        for (String url : new String[]{"https://codeforces.com/contest/4/problem/ZZZ",
                "https://cses.fi/problemset/task/9999999/",
                "https://atcoder.jp/contests/abc101/tasks/abc100_a"}) {
            try {
                service.importer(url);
                throw new AssertionError(url);
            } catch (IOException e) {
                if (!ImportProblemeService.ABSENT.equals(e.getMessage())) throw e;
            }
        }
    }
}

package service;

import java.io.IOException;
import model.Probleme;

public class ImportProblemeTest {
    private static final String CF = "https://codeforces.com/problemset/problem/4/A";
    private static final String LC = "https://leetcode.com/problems/two-sum/";
    private static final String AT = "https://atcoder.jp/contests/abc100/tasks/abc100_a";

    static class Sources extends Catalogues {
        String erreur;
        String titre = "Exemple";
        @Override
        String lire(String fichier, String url) throws IOException {
            if (erreur != null) throw new IOException(erreur);
            if (fichier.startsWith("chef-")) return """
                    {"contest_code":"ABCS2014","problem_code":"ABA14A","problem_name":"Test",
                     "difficulty_rating":"1200","computed_tags":["math"],"user_tags":["math","dp"]}
                    """;
            if (fichier.equals("atcoder.json")) return """
                    [{"id":"abc100_a","contest_id":"abc100","name":"%s"}]
                    """.formatted(titre);
            throw new AssertionError("Requête inattendue : " + url);
        }
    }

    private static void verifier(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    private static void refuser(ImportProblemeService service, String lien, String erreur)
            throws InterruptedException {
        try {
            service.importer(lien);
            throw new AssertionError(lien);
        } catch (IOException e) {
            if (!erreur.equals(e.getMessage())) throw new AssertionError(lien, e);
        }
    }

    public static void main(String[] args) throws Exception {
        Sources sources = new Sources();
        var service = new ImportProblemeService(sources, new CodeforcesService());
        for (String lien : new String[]{"", "??", "ftp://cses.fi/problemset/task/100/",
                "https://user@codeforces.com/contest/4/problem/A", "https://leetcode.com/problems/",
                "https://codeforces.com/contest/4", CF + "/../B", CF + "%2fX",
                "https://cses.fi:8443/problemset/task/1068", LC + "solutions/"}) {
            refuser(service, lien, ImportProblemeService.INVALIDE);
        }
        refuser(service, "https://codeforces.com.example.org/contest/4/problem/A",
                ImportProblemeService.NON_SUPPORTE);
        refuser(service, "https://leetcode.com/problems/unknown-test-123456/",
                ImportProblemeService.ABSENT);
        verifier(ImportProblemeService.analyser(CF).equals(ImportProblemeService.analyser(
                "http://CODEFORCES.com/contest/4/problem/a/?x=1#test")));
        verifier(ImportProblemeService.analyser("https://codeforces.com/gym/123456/problem/B")
                .url().endsWith("/gym/123456/problem/B"));
        Probleme lc = service.importer(LC + "description/?a=b#test");
        verifier(lc.getLien().equals(LC) && lc.getDifficulteAffichee().equals("Easy")
                && lc.getTags().contains("Array") && lc.getDifficulte() == null);
        Probleme at = service.importer(AT);
        verifier(at.getTags().isEmpty() && at.getDifficulteAffichee().equals("-"));
        sources.titre = " ";
        refuser(service, AT, ImportProblemeService.INDISPONIBLE);
        sources.titre = "Exemple";
        Probleme cc = service.importer("https://www.codechef.com/ABCS2014/problems/ABA14A");
        verifier(cc.getDifficulte() == 1200 && cc.getTags().size() == 2);
        for (String erreur : new String[]{ImportProblemeService.RESEAU, ImportProblemeService.INDISPONIBLE}) {
            sources.erreur = erreur;
            refuser(service, AT, erreur);
        }
        System.out.println("OK - import hors ligne");
    }
}

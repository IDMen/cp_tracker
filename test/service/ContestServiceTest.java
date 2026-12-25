package service;

import java.io.IOException;
import java.time.*;
import model.*;

public class ContestServiceTest {
    static void verifier(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    static class Sources extends ContestService {
        boolean horsLigne;
        Sources() {
            super(new CodeforcesService() {
                @Override
                protected Reponse telecharger(String methode) throws IOException {
                    throw new IOException("Hors ligne");
                }
            });
        }

        @Override
        String lire(String url) throws IOException {
            if (horsLigne) throw new IOException("Hors ligne");
            if (url.contains("codechef")) return """
                    {"status":"success","future_contests":[{"contest_code":"ABC1","contest_id":"15",
                    "contest_name":"Test","contest_start_date_iso":"2099-02-01T00:30:00+05:30",
                    "contest_duration":"120"}]}
                    """;
            if (url.endsWith("leetcode")) return """
                    {"ok":true,"data":[{"platform":"LeetCode","title":"Test",
                    "url":"https://leetcode.com/contest/weekly-1","duration":5400,
                    "startTime":"2099-01-01T23:30:00Z"}]}
                    """;
            if (url.endsWith("atcoder")) return "{\"ok\":true,\"data\":[]}";
            if (url.endsWith("/contests/")) return """
                    <div class="content"><a class="go" href="/9999999/list/">Accès</a></div>
                    """;
            if (url.endsWith("/9999999/list/")) {
                long debut = Instant.parse("2099-03-01T01:00:00Z").getEpochSecond();
                return "<h1>Test CSES</h1><script>var contest_start = " + debut
                        + "; var contest_end = " + (debut + 14400) + ";</script>";
            }
            throw new AssertionError(url);
        }
    }

    public static void main(String[] args) throws Exception {
        Sources sources = new Sources();
        var bilan = sources.actualiser();
        verifier(!bilan.echecTotal() && bilan.contests().size() == 3);
        verifier(bilan.message().contains("Codeforces : Indisponible"));
        verifier(bilan.message().contains("AtCoder : 0 contest"));
        ContestEnLigne lc = bilan.contests().get(0), chef = bilan.contests().get(1);
        verifier(lc.getDebut().equals(LocalDateTime.parse("2099-01-02T00:30")) && lc.getDureeMin() == 90);
        verifier(chef.getDebut().equals(LocalDateTime.parse("2099-01-31T20:00")) && chef.getDureeMin() == 120);
        verifier(chef.getIdExterne().equals("15") && chef.getLien().endsWith("/ABC1"));
        verifier(bilan.contests().get(2).getDureeMin() == 240);
        sources.horsLigne = true;
        var panne = sources.actualiser();
        verifier(panne.echecTotal() && panne.contests().isEmpty());
        verifier(panne.message().split("Indisponible", -1).length == 6);
        System.out.println("OK - horaires, durées, tri, panne partielle et totale");
    }
}

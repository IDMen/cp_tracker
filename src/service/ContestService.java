package service;

import com.google.gson.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import model.Contest;
import model.ContestEnLigne;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

public class ContestService {
    private static final String HIVE = "https://contest-hive.vercel.app/api/";
    private static final String CSES = "https://cses.fi";
    private static final Pattern HORAIRES = Pattern.compile(
            "var\\s+contest_start\\s*=\\s*(\\d+);\\s*var\\s+contest_end\\s*=\\s*(\\d+);");
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6)).build();
    private final CodeforcesService codeforces;
    private final Map<String, Instant> sansHoraire = new HashMap<>();

    public ContestService() {
        this(new CodeforcesService());
    }

    ContestService(CodeforcesService codeforces) {
        this.codeforces = codeforces;
    }

    public record Bilan(List<ContestEnLigne> contests, Map<String, Integer> nombres) {
        public boolean echecTotal() {
            return nombres.values().stream().allMatch(Objects::isNull);
        }

        public String message() {
            String titre = echecTotal()
                    ? "Actualisation impossible. Les contests enregistrés sont conservés."
                    : "Actualisation terminée !";
            StringBuilder texte = new StringBuilder(titre).append("\n\n");
            nombres.forEach((nom, n) -> texte.append(nom).append(" : ")
                    .append(n == null ? "Indisponible" : quantite(n)).append('\n'));
            if (!echecTotal()) texte.append("\nTotal : ").append(quantite(contests.size())).append(" à venir.");
            return texte.toString();
        }

        private String quantite(int n) {
            return n + (n > 1 ? " contests" : " contest");
        }
    }

    public Bilan actualiser() throws InterruptedException {
        Map<String, Integer> nombres = new LinkedHashMap<>();
        List<ContestEnLigne> tous = new ArrayList<>();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            Map<String, Future<List<ContestEnLigne>>> appels = new LinkedHashMap<>();
            appels.put("Codeforces", pool.submit(codeforces::prochainsContests));
            appels.put("CodeChef", pool.submit(this::codechef));
            appels.put("LeetCode", pool.submit(() -> hive("LeetCode", "leetcode.com", "/contest/")));
            appels.put("AtCoder", pool.submit(() -> hive("AtCoder", "atcoder.jp", "/contests/")));
            appels.put("CSES", pool.submit(this::cses));
            for (var appel : appels.entrySet()) {
                try {
                    List<ContestEnLigne> liste = appel.getValue().get();
                    Map<String, ContestEnLigne> uniques = new LinkedHashMap<>();
                    for (ContestEnLigne c : liste) uniques.put(c.getIdExterne(), c);
                    tous.addAll(uniques.values());
                    nombres.put(appel.getKey(), 0);
                } catch (ExecutionException e) {
                    nombres.put(appel.getKey(), null);
                }
            }
        }
        LocalDateTime maintenant = LocalDateTime.now(Contest.TUNIS);
        tous.removeIf(c -> !c.getDebut().isAfter(maintenant));
        tous.sort(Comparator.comparing(Contest::getDebut));
        for (ContestEnLigne c : tous) nombres.merge(c.getPlateforme(), 1, Integer::sum);
        return new Bilan(tous, nombres);
    }

    static ContestEnLigne enLigne(String plateforme, String id, String nom, String lien,
            Instant debut, long secondes) throws IOException {
        if (nom == null || nom.isBlank() || nom.length() > 512 || id == null
                || !id.matches("[A-Za-z0-9_-]{1,191}") || secondes <= 0) {
            throw new IOException("Données de contest invalides.");
        }
        int minutes = Math.toIntExact(Math.ceilDiv(secondes, 60));
        return new ContestEnLigne(0, nom.trim(), LocalDateTime.ofInstant(debut, Contest.TUNIS),
                minutes, plateforme, id, lien, plateforme);
    }

    String lire(String url) throws IOException, InterruptedException {
        HttpRequest requete = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "CP-Tracker/1.0").timeout(Duration.ofSeconds(12)).build();
        HttpResponse<String> reponse = client.send(requete, HttpResponse.BodyHandlers.ofString());
        if (reponse.statusCode() != 200) throw new IOException("Source indisponible.");
        return reponse.body();
    }

    private List<ContestEnLigne> codechef() throws IOException, InterruptedException {
        JsonObject racine = JSON.fromJson(lire("https://www.codechef.com/api/list/contests/all"), JsonObject.class);
        if (!"success".equals(racine.get("status").getAsString())) throw new IOException();
        List<ContestEnLigne> liste = new ArrayList<>();
        for (JsonElement element : racine.getAsJsonArray("future_contests")) {
            JsonObject c = element.getAsJsonObject();
            String code = c.get("contest_code").getAsString();
            if (!code.matches("[A-Za-z0-9_-]+")) throw new IOException();
            String id = c.has("contest_id") ? c.get("contest_id").getAsString() : code;
            Instant debut = OffsetDateTime.parse(c.get("contest_start_date_iso").getAsString()).toInstant();
            liste.add(enLigne("CodeChef", id, c.get("contest_name").getAsString(),
                    "https://www.codechef.com/" + code, debut,
                    Duration.ofMinutes(c.get("contest_duration").getAsLong()).getSeconds()));
        }
        return liste;
    }

    private List<ContestEnLigne> hive(String plateforme, String hote, String chemin)
            throws IOException, InterruptedException {
        JsonObject racine = JSON.fromJson(lire(HIVE + plateforme.toLowerCase(Locale.ROOT)), JsonObject.class);
        if (!racine.get("ok").getAsBoolean()) throw new IOException();
        List<ContestEnLigne> liste = new ArrayList<>();
        for (JsonElement element : racine.getAsJsonArray("data")) {
            JsonObject c = element.getAsJsonObject();
            URI uri = URI.create(c.get("url").getAsString());
            String path = uri.getRawPath().replaceFirst("/$", "");
            if (!hote.equalsIgnoreCase(uri.getHost()) || !path.startsWith(chemin)
                    || !plateforme.equalsIgnoreCase(c.get("platform").getAsString())) throw new IOException();
            liste.add(enLigne(plateforme, path.substring(chemin.length()), c.get("title").getAsString(),
                    "https://" + hote + path, Instant.parse(c.get("startTime").getAsString()),
                    c.get("duration").getAsLong()));
        }
        return liste;
    }

    private List<ContestEnLigne> cses() throws IOException, InterruptedException {
        var liens = Jsoup.parse(lire(CSES + "/contests/")).select(".content a.go[href]");
        if (liens.isEmpty()) throw new IOException("Calendrier CSES indisponible.");
        List<ContestEnLigne> liste = new ArrayList<>();
        // Les horaires ne figurent que sur les pages individuelles. Éviter de relire les archives.
        Path cache = Path.of(System.getProperty("user.home"), ".cp-tracker", "cache", "cses-contests.txt");
        Set<String> archives = new HashSet<>();
        try {
            if (Files.isRegularFile(cache) && Files.getLastModifiedTime(cache).toInstant()
                    .isAfter(Instant.now().minus(Duration.ofDays(7)))) {
                archives.addAll(Files.readAllLines(cache));
            }
        } catch (IOException ignore) { }
        int dejaConnus = archives.size();
        boolean premier = true;
        for (Element lien : liens) {
            String chemin = lien.attr("href");
            if (!chemin.matches("/[0-9]+/list/")) throw new IOException();
            if (archives.contains(chemin) || sansHoraire.getOrDefault(chemin, Instant.EPOCH)
                    .isAfter(Instant.now())) continue;
            if (!premier) Thread.sleep(500);
            premier = false;
            String page = lire(CSES + chemin);
            Matcher horaires = HORAIRES.matcher(page);
            if (!horaires.find()) throw new IOException("Horaires CSES indisponibles.");
            long debut = Long.parseLong(horaires.group(1)), fin = Long.parseLong(horaires.group(2));
            if (debut == 0 && fin == 0) {
                sansHoraire.put(chemin, Instant.now().plus(Duration.ofMinutes(30)));
                continue;
            }
            if (fin <= debut) throw new IOException();
            if (fin <= Instant.now().getEpochSecond()) {
                archives.add(chemin);
                continue;
            }
            String nom = Jsoup.parse(page).selectFirst("h1").text();
            liste.add(enLigne("CSES", chemin.split("/")[1], nom, CSES + chemin,
                    Instant.ofEpochSecond(debut), fin - debut));
        }
        if (archives.size() > dejaConnus) {
            try {
                Files.createDirectories(cache.getParent());
                Files.write(cache, archives);
            } catch (IOException ignore) { }
        }
        return liste;
    }
}

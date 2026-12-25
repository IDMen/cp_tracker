package service;

import com.google.gson.*;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.*;
import java.util.*;
import model.*;

// Appelle l'API Codeforces et transforme le JSON en objets du model
public class CodeforcesService {

    private static final String BASE = "https://codeforces.com/api/";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private static final String INDISPONIBLE =
            "Impossible de vérifier le handle Codeforces. Veuillez réessayer.";
    private static final String ABSENT = "Ce handle Codeforces n'existe pas.";
    private static long dernierAppel = 0;
    private static JsonArray catalogue;
    private static long expiration;
    private final HttpClient client = HttpClient.newHttpClient();

    // ==================== CE QUE L'INTERFACE UTILISE ====================
    private JsonObject profil(String handle) throws IOException, InterruptedException {
        if (handle == null || !handle.matches("[A-Za-z0-9_.-]{1,50}")) {
            throw new IOException("Saisissez un handle Codeforces valide.");
        }
        JsonElement resultat = appeler("user.info?handles=" + handle);
        if (resultat != null && resultat.isJsonArray() && resultat.getAsJsonArray().isEmpty()) {
            throw new IOException(ABSENT);
        }
        if (resultat == null || !resultat.isJsonArray()
                || resultat.getAsJsonArray().size() != 1
                || !resultat.getAsJsonArray().get(0).isJsonObject()) {
            throw new IOException(INDISPONIBLE);
        }
        JsonObject u = resultat.getAsJsonArray().get(0).getAsJsonObject();
        JsonElement nom = u.get("handle");
        if (nom == null || !nom.isJsonPrimitive() || !nom.getAsJsonPrimitive().isString()
                || !nom.getAsString().matches("[A-Za-z0-9_.-]{1,50}")
                || !handle.equalsIgnoreCase(nom.getAsString())) {
            throw new IOException(INDISPONIBLE);
        }
        return u;
    }

    public static final class HandleVerifie {
        private final Duel.Profil infos;

        private HandleVerifie(JsonObject u) {
            infos = new Duel.Profil(texte(u, "handle"), entier(u, "rating"),
                    entier(u, "maxRating"), texte(u, "rank"), texte(u, "titlePhoto"));
        }
        public String valeur() { return infos.handle(); }
        public Duel.Profil infos() { return infos; }
    }

    public HandleVerifie verifierHandle(String handle) throws IOException, InterruptedException {
        return new HandleVerifie(profil(handle));
    }

    public DonneesCodeforces charger(String handle)
            throws IOException, InterruptedException {
        JsonObject u = profil(handle);
        String h = URLEncoder.encode(u.get("handle").getAsString(), StandardCharsets.UTF_8);

        List<ChangementRating> historique = new ArrayList<>();
        for (JsonElement e : appeler("user.rating?handle=" + h).getAsJsonArray()) {
            JsonObject c = e.getAsJsonObject();
            historique.add(new ChangementRating(
                    c.get("contestId").getAsInt(),
                    c.get("contestName").getAsString(),
                    c.get("rank").getAsInt(),
                    c.get("oldRating").getAsInt(),
                    c.get("newRating").getAsInt(),
                    date(c.get("ratingUpdateTimeSeconds"))));
        }

        List<Soumission> soumissions = new ArrayList<>();
        for (JsonElement e : appeler("user.status?handle=" + h).getAsJsonArray()) {
            JsonObject s = e.getAsJsonObject();
            Probleme pb = lireProbleme(s.getAsJsonObject("problem"));
            // verdict absent ou TESTING : la correction n'est pas finie
            String verdict = texte(s, "verdict");
            if (pb == null || verdict == null || verdict.equals("TESTING")) continue;
            soumissions.add(new Soumission(s.get("id").getAsLong(), pb,
                    verdict, texte(s, "programmingLanguage"),
                    date(s.get("creationTimeSeconds"))));
        }
        return new DonneesCodeforces(u.get("handle").getAsString(),
                entier(u, "rating"), entier(u, "maxRating"),
                texte(u, "rank"), historique, soumissions);
    }

    public List<ContestEnLigne> prochainsContests()
            throws IOException, InterruptedException {
        List<ContestEnLigne> liste = new ArrayList<>();
        for (JsonElement e : appeler("contest.list?gym=false").getAsJsonArray()) {
            JsonObject c = e.getAsJsonObject();
            if ("BEFORE".equals(texte(c, "phase"))) {
                String id = Integer.toString(c.get("id").getAsInt());
                liste.add(ContestService.enLigne("Codeforces", id, texte(c, "name"),
                        "https://codeforces.com/contest/" + id,
                        Instant.ofEpochSecond(c.get("startTimeSeconds").getAsLong()),
                        c.get("durationSeconds").getAsLong()));
            }
        }
        return liste;
    }

    // On garde seulement les problèmes proches du niveau de l'utilisateur
    public List<Probleme> problemes(int min, int max)
            throws IOException, InterruptedException {
        List<Probleme> liste = new ArrayList<>();
        for (JsonElement e : catalogue()) {
            Probleme pb = lireProbleme(e.getAsJsonObject());
            if (pb != null && pb.getDifficulte() != null
                    && pb.getDifficulte() >= min && pb.getDifficulte() <= max) {
                liste.add(pb);
            }
        }
        return liste;
    }

    public Set<String> tags() throws IOException, InterruptedException {
        Set<String> noms = new TreeSet<>();
        for (JsonElement e : catalogue()) {
            if (e.getAsJsonObject().get("tags") instanceof JsonArray tags) {
                for (JsonElement tag : tags) noms.add(tag.getAsString());
            }
        }
        return noms;
    }

    public record Envoi(long id, int concours, String indice, long date, String verdict) {}

    public List<Envoi> envois(String handle, long depuis) throws IOException, InterruptedException {
        return envois(handle, depuis, false);
    }

    List<Envoi> envois(String handle, long depuis, boolean individuel) throws IOException, InterruptedException {
        String h = URLEncoder.encode(handle, StandardCharsets.UTF_8);
        List<Envoi> liste = new ArrayList<>();
        Set<Long> vus = new HashSet<>();
        int taille = 1000;
        for (int debut = 1; ; ) {
            JsonElement resultat = appeler("user.status?handle=" + h + "&from=" + debut + "&count=" + taille);
            if (!(resultat instanceof JsonArray page)) throw new IOException(INDISPONIBLE);
            boolean anciens = false;
            int avant = vus.size();
            for (JsonElement e : page) {
                JsonObject s = e.getAsJsonObject();
                long id = s.get("id").getAsLong();
                if (!vus.add(id)) continue;
                long date = s.get("creationTimeSeconds").getAsLong();
                if (date < depuis) {
                    anciens = true;
                    continue;
                }
                JsonObject pb = s.getAsJsonObject("problem");
                if (individuel) {
                    JsonObject auteur = s.getAsJsonObject("author");
                    JsonArray membres = auteur.getAsJsonArray("members");
                    if (auteur.has("teamId") || auteur.has("teamName") || membres.size() != 1
                            || !handle.equalsIgnoreCase(texte(membres.get(0).getAsJsonObject(), "handle")))
                        continue;
                }
                if (pb.has("contestId")) {
                    if (texte(pb, "index") == null) throw new IOException("Historique Codeforces incomplet.");
                    String verdict = s.get("verdict") instanceof JsonPrimitive v ? v.getAsString() : null;
                    liste.add(new Envoi(id, pb.get("contestId").getAsInt(), texte(pb, "index"), date, verdict));
                }
            }
            if (anciens || page.isEmpty() || depuis > 0 && page.size() < taille) return liste;
            if (avant == vus.size()) throw new IOException("Historique Codeforces incomplet.");
            debut += page.size();
        }
    }

    private JsonArray catalogue() throws IOException, InterruptedException {
        synchronized (CodeforcesService.class) {
            if (catalogue == null || System.currentTimeMillis() >= expiration) {
                JsonArray donnees = appeler("problemset.problems").getAsJsonObject()
                        .getAsJsonArray("problems");
                if (donnees == null || donnees.isEmpty()) {
                    throw new IOException(ImportProblemeService.INDISPONIBLE);
                }
                catalogue = donnees;
                expiration = System.currentTimeMillis() + Duration.ofHours(6).toMillis();
            }
            return catalogue;
        }
    }

    public Probleme probleme(int concours, String index, boolean gym)
            throws IOException, InterruptedException {
        JsonArray liste;
        try {
            liste = gym ? appeler(requeteGym(concours)).getAsJsonObject()
                    .getAsJsonArray("problems") : catalogue();
        } catch (IOException e) {
            throw new IOException(e.getCause() instanceof IOException
                    ? ImportProblemeService.RESEAU : ImportProblemeService.INDISPONIBLE, e);
        }
        if (liste == null || liste.isEmpty()) throw new IOException(ImportProblemeService.INDISPONIBLE);
        for (JsonElement element : liste) {
            JsonObject p = element.getAsJsonObject();
            if (p.has("contestId") && p.get("contestId").getAsInt() == concours
                    && index.equalsIgnoreCase(texte(p, "index"))) {
                return lireProbleme(p);
            }
        }
        throw new IOException(ImportProblemeService.ABSENT);
    }

    private String requeteGym(int concours) throws IOException {
        String cle = System.getenv("CODEFORCES_API_KEY");
        String secret = System.getenv("CODEFORCES_API_SECRET");
        if (cle == null || !cle.matches("[a-zA-Z0-9_-]+") || secret == null || secret.isBlank()) {
            throw new IOException(ImportProblemeService.INDISPONIBLE);
        }
        String methode = "contest.standings?apiKey=" + cle + "&contestId=" + concours
                + "&count=1&from=1&time=" + Instant.now().getEpochSecond();
        String prefixe = UUID.randomUUID().toString().substring(0, 6);
        try {
            byte[] signature = MessageDigest.getInstance("SHA-512").digest(
                    (prefixe + "/" + methode + "#" + secret).getBytes(StandardCharsets.UTF_8));
            return methode + "&apiSig=" + prefixe + HexFormat.of().formatHex(signature);
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    // ==================== APPEL HTTP ====================
    private JsonElement appeler(String methode)
            throws IOException, InterruptedException {
        boolean profil = methode.startsWith("user.info?");
        String erreur = profil ? INDISPONIBLE : "Codeforces est indisponible.";
        Reponse reponse;
        JsonObject r;
        try {
            reponse = telecharger(methode);
            r = JSON.fromJson(reponse.contenu(), JsonObject.class);
        } catch (IOException | JsonParseException e) {
            throw new IOException(profil ? INDISPONIBLE : e.getMessage(), e);
        }
        if (r == null) throw new IOException(erreur);
        if (reponse.code() == 200 && new JsonPrimitive("OK").equals(r.get("status"))) {
            return r.get("result");
        }
        if ((reponse.code() == 400 || reponse.code() == 200)
                && new JsonPrimitive("FAILED").equals(r.get("status"))
                && r.get("comment") instanceof JsonPrimitive commentaire && commentaire.isString()) {
            String detail = commentaire.getAsString();
            if (!profil) throw new IOException("Codeforces : " + detail);
            if (detail.toLowerCase(Locale.ROOT).contains("not found")) {
                throw new IOException(ABSENT);
            }
        }
        throw new IOException(erreur);
    }

    public record Reponse(int code, String contenu) {}

    protected Reponse telecharger(String methode)
            throws IOException, InterruptedException {
        respecterLimite();
        HttpRequest requete = HttpRequest.newBuilder(URI.create(BASE + methode))
                .timeout(Duration.ofSeconds(methode.startsWith("contest.list?") ? 12 : 60)).build();
        try {
            HttpResponse<String> reponse = client.send(requete, HttpResponse.BodyHandlers.ofString());
            return new Reponse(reponse.statusCode(), reponse.body());
        } catch (IOException e) {
            throw new IOException("Vérifiez votre connexion Internet.", e);
        }
    }

    // Au maximum 1 requête toutes les 2 secondes
    private static synchronized void respecterLimite()
            throws InterruptedException {
        long attente = dernierAppel + 2100 - System.currentTimeMillis();
        if (attente > 0) Thread.sleep(attente);
        dernierAppel = System.currentTimeMillis();
    }

    // ==================== LECTURE DU JSON ====================
    private static Probleme lireProbleme(JsonObject p) {
        if (!p.has("contestId")) return null;
        int contest = p.get("contestId").getAsInt();
        String index = p.get("index").getAsString();
        String lien = contest >= 100000
                ? "https://codeforces.com/gym/" + contest + "/problem/" + index
                : "https://codeforces.com/problemset/problem/" + contest + "/" + index;
        if (!(p.get("name") instanceof JsonPrimitive nom) || !nom.isString()
                || nom.getAsString().isBlank()) return null;
        Probleme pb = new Probleme(0, "Codeforces", contest + index,
                nom.getAsString(), lien, p.get("rating") instanceof JsonPrimitive n
                        && n.isNumber() ? n.getAsInt() : null);
        if (p.get("tags") instanceof JsonArray) {
            for (JsonElement t : p.getAsJsonArray("tags")) {
                if (t instanceof JsonPrimitive tag && tag.isString() && !tag.getAsString().isBlank()) {
                    pb.getTags().add(tag.getAsString());
                }
            }
        }
        return pb;
    }

    private static Integer entier(JsonObject o, String cle) {
        return o.get(cle) instanceof JsonPrimitive v ? v.getAsInt() : null;
    }

    private static String texte(JsonObject o, String cle) {
        return o.get(cle) instanceof JsonPrimitive v ? v.getAsString() : null;
    }

    private static LocalDateTime date(JsonElement secondes) {
        return LocalDateTime.ofInstant(
                Instant.ofEpochSecond(secondes.getAsLong()),
                ZoneId.systemDefault());
    }
}

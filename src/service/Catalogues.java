package service;

import com.google.gson.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

class Catalogues {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(12)).build();
    private static final Path CACHE = Path.of(System.getProperty("user.home"), ".cp-tracker", "cache");
    private static long dernierAcces;
    private final Map<String, JsonObject> index = new HashMap<>();

    JsonObject index(String nom) throws IOException {
        if (!index.containsKey(nom)) {
            try (InputStream flux = getClass().getResourceAsStream("/catalogues/" + nom + ".json")) {
                if (flux == null) throw new IOException(ImportProblemeService.INDISPONIBLE);
                index.put(nom, JsonParser.parseReader(new InputStreamReader(flux,
                        StandardCharsets.UTF_8)).getAsJsonObject());
            }
        }
        return index.get(nom);
    }

    synchronized String lire(String fichier, String url) throws IOException, InterruptedException {
        Path chemin = CACHE.resolve(fichier);
        try {
            if (Files.isRegularFile(chemin) && System.currentTimeMillis()
                    - Files.getLastModifiedTime(chemin).toMillis() < Duration.ofDays(1).toMillis()) {
                return Files.readString(chemin);
            }
        } catch (IOException ignore) { }
        String contenu = telecharger(url);
        if (fichier.endsWith(".json")) {
            JsonElement racine = JSON.fromJson(contenu, JsonElement.class);
            if (racine == null || (!racine.isJsonArray() && !racine.isJsonObject())) {
                throw new IOException(ImportProblemeService.INDISPONIBLE);
            }
            if (fichier.startsWith("chef-")) {
                JsonObject metadata = new JsonObject();
                for (String cle : new String[]{"problem_code", "contest_code", "problem_name",
                        "difficulty_rating", "user_tags", "computed_tags"}) {
                    metadata.add(cle, racine.getAsJsonObject().get(cle));
                }
                contenu = metadata.toString();
            }
        } else if (!contenu.contains("/problemset/task/")) {
            throw new IOException(ImportProblemeService.INDISPONIBLE);
        }
        try {
            Files.createDirectories(CACHE);
            Path tmp = Files.createTempFile(CACHE, "catalogue", ".tmp");
            Files.writeString(tmp, contenu);
            Files.move(tmp, chemin, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignore) { }
        return contenu;
    }

    private static synchronized String telecharger(String url) throws IOException, InterruptedException {
        long attente = dernierAcces + 1200 - System.currentTimeMillis();
        if (attente > 0) Thread.sleep(attente);
        HttpRequest requete = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(40)).header("User-Agent", "CP-Tracker/1.0").build();
        HttpResponse<String> reponse;
        try {
            reponse = CLIENT.send(requete, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IOException(ImportProblemeService.RESEAU, e);
        } finally {
            dernierAcces = System.currentTimeMillis();
        }
        if (reponse.statusCode() != 200 || reponse.body().isBlank()) {
            throw new IOException(ImportProblemeService.INDISPONIBLE);
        }
        return reponse.body();
    }
}

package com.example.puff.launcher;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Searches Modrinth and installs Fabric mods into a profile's mods folder. Hashes are checked first. */
public final class ModrinthClient {
    private static final String API = "https://api.modrinth.com/v2";
    // Modrinth asks API clients to identify themselves. Replace the contact before release.
    private static final String USER_AGENT = "PuffLauncher/1.0.0 (contact: your-email-or-site)";

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private ModrinthClient() {}

    public record Hit(String slug, String title) {}

    public static List<Hit> search(String query, String gameVersion) throws IOException, InterruptedException {
        String facets = "[[\"project_type:mod\"],[\"categories:fabric\"],[\"versions:" + gameVersion + "\"]]";
        String url = API + "/search?limit=20&query=" + enc(query) + "&facets=" + enc(facets);
        JsonObject root = JsonParser.parseString(get(url)).getAsJsonObject();

        List<Hit> results = new ArrayList<>();
        for (JsonElement el : root.getAsJsonArray("hits")) {
            JsonObject hit = el.getAsJsonObject();
            results.add(new Hit(hit.get("slug").getAsString(), hit.get("title").getAsString()));
        }
        return results;
    }

    /** Downloads the newest Fabric build for the game version, verifies SHA-512, and saves it. */
    public static String install(String slug, String gameVersion, Path modsDir) throws Exception {
        String loaders = enc("[\"fabric\"]");
        String versions = enc("[\"" + gameVersion + "\"]");
        JsonArray builds = JsonParser.parseString(
                get(API + "/project/" + enc(slug) + "/version?loaders=" + loaders + "&game_versions=" + versions))
                .getAsJsonArray();
        if (builds.isEmpty()) {
            throw new IOException("No Fabric build of " + slug + " for " + gameVersion);
        }

        JsonObject build = builds.get(0).getAsJsonObject();
        JsonObject file = null;
        for (JsonElement el : build.getAsJsonArray("files")) {
            JsonObject candidate = el.getAsJsonObject();
            if (candidate.get("primary").getAsBoolean()) {
                file = candidate;
                break;
            }
        }
        if (file == null) file = build.getAsJsonArray("files").get(0).getAsJsonObject();

        String url = file.get("url").getAsString();
        // Keep only the file name, so a bad name can't write outside the mods folder.
        String filename = Path.of(file.get("filename").getAsString()).getFileName().toString();
        String expected = file.getAsJsonObject("hashes").get("sha512").getAsString();

        byte[] data = getBytes(url);
        if (!sha512Hex(data).equalsIgnoreCase(expected)) {
            throw new IOException("Hash mismatch for " + filename + ", not installed");
        }

        Files.createDirectories(modsDir);
        Path tmp = modsDir.resolve(filename + ".part");
        Files.write(tmp, data);
        Files.move(tmp, modsDir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
        return filename;
    }

    private static HttpRequest request(String url) {
        return HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", USER_AGENT)
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();
    }

    private static String get(String url) throws IOException, InterruptedException {
        HttpResponse<String> res = HTTP.send(request(url), HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new IOException("Modrinth returned HTTP " + res.statusCode());
        return res.body();
    }

    private static byte[] getBytes(String url) throws IOException, InterruptedException {
        HttpResponse<byte[]> res = HTTP.send(request(url), HttpResponse.BodyHandlers.ofByteArray());
        if (res.statusCode() != 200) throw new IOException("Download failed: HTTP " + res.statusCode());
        return res.body();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String sha512Hex(byte[] data) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-512").digest(data);
        StringBuilder sb = new StringBuilder();
        for (byte b : digest) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}

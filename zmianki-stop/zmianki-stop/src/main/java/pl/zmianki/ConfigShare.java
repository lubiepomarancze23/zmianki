package pl.zmianki;

import com.google.gson.Gson;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** Udostępnianie configów przez 10-cyfrowy kod (Firebase Realtime Database). */
final class ConfigShare {
    /** Adres bazy bez ukośnika na końcu, np. https://moja-baza-default-rtdb.europe-west1.firebasedatabase.app */
    private static final String DB = "";

    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    private ConfigShare() {}

    static boolean ready() {
        return !DB.isEmpty();
    }

    static String randomCode() {
        return String.format("%010d", RANDOM.nextLong(10_000_000_000L));
    }

    private static HttpRequest.Builder request(String code) {
        return HttpRequest.newBuilder(URI.create(DB + "/configs/" + code + ".json")).timeout(TIMEOUT);
    }

    /** Wysyła config pod nowym kodem. Raz zapisanego kodu nie da się nadpisać (pilnują tego reguły bazy). */
    static CompletableFuture<Void> upload(String code, String json) {
        HttpRequest put = request(code)
                .PUT(HttpRequest.BodyPublishers.ofString(new Gson().toJson(json)))
                .build();
        return HTTP.sendAsync(put, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
            if (response.statusCode() != 200) throw new IllegalStateException("HTTP " + response.statusCode());
        });
    }

    /** Pobiera config; null, gdy takiego kodu nie ma. */
    static CompletableFuture<String> download(String code) {
        return HTTP.sendAsync(request(code).GET().build(), HttpResponse.BodyHandlers.ofString()).thenApply(response -> {
            if (response.statusCode() != 200) throw new IllegalStateException("HTTP " + response.statusCode());
            return new Gson().fromJson(response.body(), String.class);
        });
    }
}

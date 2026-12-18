package ca.uhn.fhir.jpa.starter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class FixtureLoader {
  private static final Logger log = LoggerFactory.getLogger(FixtureLoader.class);

  private FixtureLoader() {}

  static void load(ObjectMapper mapper, Path directory, int port) {
    URI fhirBase = URI.create("http://localhost:" + port + "/test-ehr/r4/");
    try (Stream<Path> files = Files.list(directory)) {
      List<Path> resources = files
          .filter(file -> !file.getFileName().toString().startsWith("."))
          .sorted()
          .toList();
      HttpClient client = HttpClient.newBuilder()
          .version(HttpClient.Version.HTTP_1_1)
          .connectTimeout(Duration.ofSeconds(10))
          .build();
      awaitMetadata(client, fhirBase);

      for (Path resource : resources) {
        log.info("Loading FHIR fixture {}", resource.getFileName());
        byte[] body = Files.readAllBytes(resource);
        JsonNode json = mapper.readTree(body);
        String type = json.path("resourceType").asText();
        String id = json.path("id").asText();
        if (!type.matches("[A-Za-z][A-Za-z0-9]*") || !id.matches("[A-Za-z0-9.-]{1,64}")) {
          throw new IOException("Invalid resourceType or id in " + resource);
        }

        HttpRequest request = HttpRequest.newBuilder(fhirBase.resolve(type + "/" + id))
            .header("Content-Type", "application/json")
            .timeout(Duration.ofMinutes(2))
            .PUT(HttpRequest.BodyPublishers.ofByteArray(body))
            .build();
        int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        if (status < 200 || status >= 300) {
          throw new IOException("FHIR server returned HTTP " + status + " for " + resource);
        }
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      log.warn("FHIR fixture loading was interrupted", exception);
    } catch (IOException exception) {
      log.error("FHIR fixture loading stopped", exception);
    }
  }

  private static void awaitMetadata(HttpClient client, URI fhirBase)
      throws IOException, InterruptedException {
    // A first request initializes HAPI's metadata and startup interceptor before any fixture PUT.
    HttpRequest request = HttpRequest.newBuilder(fhirBase.resolve("metadata"))
        .timeout(Duration.ofMinutes(2))
        .GET()
        .build();
    for (int attempt = 1; ; attempt++) {
      try {
        int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        if (status == 200) {
          return;
        }
        if (status < 500 || attempt == 3) {
          throw new IOException("FHIR metadata returned HTTP " + status);
        }
      } catch (HttpTimeoutException exception) {
        if (attempt == 3) {
          throw exception;
        }
      }
      Thread.sleep(1_000);
    }
  }
}

package eu.wohlben.qits.orchestrator.ingress;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.vertx.core.http.HttpMethod;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * qits-orchestrator's callers through the gate (qits-3260), on 8080 (where the edge proxies) and on
 * 443 (where they land after the cutover), each in the credential form its code sends:
 *
 * <ul>
 *   <li>The landing app ({@code processes.operations.ts}): a person's JWT from the landing origin,
 *       with CORS.
 *   <li>The {@code qits} CLI and its MCP service ({@code OrchestratorApi}): a person's JWT on a
 *       workstation, a {@code qits_tok_} in a container.
 *   <li>A signed-in browser on swagger-ui and the API document ({@code api-docs}), with the {@code
 *       qits-session} cookie alone.
 *   <li>The deployer's probe: health, with no credential.
 * </ul>
 */
@QuarkusTest
@TestProfile(DirectIngressProfile.class)
class IngressCallersTest extends IngressCallers {

  private static final String PROCESSES = "/orchestrator/api/processes";

  @Test
  void theLandingPageReadsTheProcessesWithAPersonsJwt() throws Exception {
    for (boolean ssl : PORTS) {
      Answer preflight =
          send(
              ssl,
              HttpMethod.OPTIONS,
              PROCESSES,
              headers(
                  "Origin", LANDING,
                  "Access-Control-Request-Method", "GET",
                  "Access-Control-Request-Headers", "authorization"));
      assertEquals(204, preflight.status(), port(ssl));
      assertEquals(LANDING, preflight.headers().get("Access-Control-Allow-Origin"), port(ssl));
      Answer read =
          send(ssl, HttpMethod.GET, PROCESSES, with(bearer(jwt("qits:admin")), "Origin", LANDING));
      assertEquals(200, read.status(), port(ssl) + ": " + read.text());
      assertEquals(LANDING, read.headers().get("Access-Control-Allow-Origin"), port(ssl));
      assertEquals("true", read.headers().get("Access-Control-Allow-Credentials"), port(ssl));
    }
  }

  @Test
  void theCliReadsWithACommissionedToken() throws Exception {
    stubIntrospection("qits:agent");
    for (boolean ssl : PORTS) {
      Answer read = send(ssl, HttpMethod.GET, PROCESSES, bearer("qits_tok_agent-0001"));
      assertEquals(200, read.status(), port(ssl) + ": " + read.text());
      Answer runs =
          send(ssl, HttpMethod.GET, PROCESSES + "/gc/runs", bearer("qits_tok_agent-0001"));
      assertEquals(200, runs.status(), port(ssl) + ": " + runs.text());
    }
  }

  @Test
  void aSignedInBrowserReadsSwaggerWithItsCookie() throws Exception {
    stubSession();
    for (boolean ssl : PORTS) {
      Map<String, String> cookie = headers("Cookie", SESSION);
      assertEquals(200, send(ssl, HttpMethod.GET, "/orchestrator/q/openapi", cookie).status());
      assertEquals(200, send(ssl, HttpMethod.GET, "/orchestrator/q/swagger-ui/", cookie).status());
      assertEquals(401, send(ssl, HttpMethod.GET, PROCESSES, cookie).status(), port(ssl));
    }
  }

  @Test
  void onlyHealthIsAnonymous() throws Exception {
    for (boolean ssl : PORTS) {
      assertEquals(
          200,
          send(ssl, HttpMethod.GET, "/orchestrator/q/health/ready", Map.of()).status(),
          port(ssl));
      assertEquals(401, send(ssl, HttpMethod.GET, PROCESSES, Map.of()).status(), port(ssl));
      assertEquals(401, send(ssl, HttpMethod.GET, "/orchestrator/q/openapi", Map.of()).status());
    }
  }

  @Test
  void aTlsRequestForAnotherNameIs421() throws Exception {
    assertEquals(
        421,
        send(
                true,
                HttpMethod.GET,
                "/orchestrator/q/health/ready",
                Map.of(),
                null,
                "mirror.qits.example.test")
            .status());
  }
}

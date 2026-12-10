package eu.wohlben.qits.orchestrator.process.gc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/**
 * The five readers the pin sources brought with them — the registry plane's, and the two effective
 * launch reads — over the answers they are written for and over answers they are not.
 *
 * <p><b>A missing field answers a sentence, never a throw.</b> That is the rule the whole class
 * keeps — a peer that answered 200 with a shape this does not recognise is a SUCCEEDED step with a
 * thin caption, because the body is stored whole beside it and nothing is lost by a summary that
 * could not read it. It is asserted here rather than only through a run: a summariser that threw
 * would be caught by {@code StepResult.of} and turned into a caption nobody would read twice.
 *
 * <p>Not a {@code @QuarkusTest}: these are functions of a tree.
 */
class GcSummariesTest {

  private static final ObjectMapper JSON = new ObjectMapper();

  private static JsonNode json(String text) {
    try {
      return JSON.readTree(text);
    } catch (Exception e) {
      throw new IllegalStateException("not JSON: " + text, e);
    }
  }

  @Test
  void theStoreSummaryIsTheRegistrysOwnFourFigures() {
    assertEquals(
        "store 51.2 GB (oci 50.7 GB, docs 164.2 MB, sboms 112.6 MB)",
        GcSummaries.storeUsage(
            json(
                """
                {"diskTotalBytes":51200000000,"ociUnionBytes":50700000000,
                 "docsBytes":164200000,"sbomBytes":112600000}
                """)));
  }

  @Test
  void aStoreAnswerWithNothingInItReadsAsZeroesRatherThanFailing() {
    assertEquals("no store figures in the answer", GcSummaries.storeUsage(null));
    assertEquals(
        "store 0 B (oci 0 B, docs 0 B, sboms 0 B)", GcSummaries.storeUsage(json("{\"nope\":1}")));
  }

  @Test
  void theDependencyPinsCountBothTheReferencesAndWhoMakesThem() {
    assertEquals(
        "3 manifest pins across 2 repositories",
        GcSummaries.dependencyPins(
            json(
                """
                {"repositories":[{"name":"qits-githost-service"},{"name":"qits-workspace-daemon"}],
                 "pins":[{"ecosystem":"maven","name":"eu.wohlben.qits:qits-blobstore"},
                         {"ecosystem":"npm","name":"@qits/ui-components"},
                         {"ecosystem":"docker","name":"qits/workspace-base"}]}
                """)));
    // One of each, because a plural that reads "1 manifest pins" is the kind of line an operator
    // stops trusting.
    assertEquals(
        "1 manifest pin across 1 repository",
        GcSummaries.dependencyPins(
            json("{\"repositories\":[{\"name\":\"qits-ci-service\"}],\"pins\":[{\"name\":\"a\"}]}")));
  }

  @Test
  void aDependencyAnswerThisReaderDoesNotRecogniseIsStillASentence() {
    assertEquals("0 manifest pins across 0 repositories", GcSummaries.dependencyPins(null));
    assertEquals(
        "0 manifest pins across 0 repositories",
        GcSummaries.dependencyPins(json("{\"message\":\"never scanned\"}")));
  }

  @Test
  void theLaunchPinsSayWhoseStartTheyAreAboutAndThatItIsTodays() {
    // "today": these say what the service running now would actually pull.
    assertEquals(
        "2 launch images — what a workspace/editor start would pull today",
        GcSummaries.workspaceLaunchPins(
            json(
                """
                {"pins":[{"image":"qits/workspace","version":"2026.903.120000",
                          "launches":"workspace"},
                         {"image":"qits/workspace-editor","version":"2026.904.100239",
                          "launches":"editor"}]}
                """)));
    assertEquals(
        "2 launch images — what an agent/refinement start would pull today",
        GcSummaries.projectLaunchPins(
            json(
                """
                {"pins":[{"image":"qits/project-agent","version":"2026.903.090000",
                          "launches":"agent"},
                         {"image":"qits/workspace","version":"2026.903.120000",
                          "launches":"refinement"}]}
                """)));
  }

  @Test
  void theTagSweepReportsWhatWasDecommissionedByHostAndTwinAndWhatWasKept() {
    assertEquals(
        "3 tags decommissioned across 2 repositories (2 host, 2 twin); kept: newest 40,"
            + " pinnedVersion 6, gitlink 3, inFlight 1, young 2; 1 error",
        GcSummaries.tagsSweep(
            json(
                """
                {"dryRun":false,"repositories":2,"examined":52,
                 "deleted":[{"repository":"qits-ci","tag":"2026.814.090000","host":true,"twin":true},
                            {"repository":"qits-ci","tag":"2026.813.070000","host":true,"twin":false},
                            {"repository":"qits-docs","tag":"2026.812.050000","host":false,
                             "twin":true}],
                 "kept":{"newest":40,"pinnedVersion":6,"gitlink":3,"inFlight":1,"young":2},
                 "errors":["qits-gateway: push failed"]}
                """)));
  }

  @Test
  void theTagSweepOnADryRunSaysWouldDecommissionInsteadOfDecommissioned() {
    assertEquals(
        "1 tags would be decommissioned across 1 repositories (1 host, 0 twin); kept: newest 0,"
            + " pinnedVersion 0, gitlink 0, inFlight 0, young 0; 0 errors",
        GcSummaries.tagsSweep(
            json(
                """
                {"dryRun":true,"repositories":1,"examined":1,
                 "deleted":[{"repository":"qits-ci","tag":"2026.814.090000","host":true,
                             "twin":false}],
                 "kept":{"newest":0,"pinnedVersion":0,"gitlink":0,"inFlight":0,"young":0},
                 "errors":[]}
                """)));
  }

  @Test
  void aTagSweepAnswerThisReaderDoesNotRecogniseIsStillASentence() {
    assertEquals("no tag-sweep report in the answer", GcSummaries.tagsSweep(null));
    assertEquals(
        "0 tags decommissioned across 0 repositories (0 host, 0 twin); kept: newest 0,"
            + " pinnedVersion 0, gitlink 0, inFlight 0, young 0; 0 errors",
        GcSummaries.tagsSweep(json("{\"message\":\"never scanned\"}")));
  }

  @Test
  void aLaunchPinAnswerCanBeSingularEmptyOrUnreadableAndIsStillASentence() {
    assertEquals(
        "1 launch image — what a workspace/editor start would pull today",
        GcSummaries.workspaceLaunchPins(json("{\"pins\":[{\"image\":\"qits/workspace\"}]}")));
    // A service with no version set launches nothing pinnable, and that is an answer rather than a
    // fault — the contract says a blank version omits the row.
    assertEquals(
        "0 launch images — what an agent/refinement start would pull today",
        GcSummaries.projectLaunchPins(json("{\"pins\":[]}")));
    assertEquals(
        "0 launch images — what a workspace/editor start would pull today",
        GcSummaries.workspaceLaunchPins(null));
    assertEquals(
        "0 launch images — what an agent/refinement start would pull today",
        GcSummaries.projectLaunchPins(json("{\"message\":\"forbidden\"}")));
  }

  @Test
  void theArtifactsSweepReportsBlobsUnlinkedAndBytesReclaimed() {
    assertEquals(
        "91 blobs unlinked, 17.8 GB reclaimed",
        GcSummaries.artifactsSweep(
            json(
                """
                {"dryRun":false,"aborted":null,
                 "sweep":{"blobsUnlinked":91,"bytesReclaimed":17800000000,
                          "withheldByGraceWindow":4,"withheldBytes":100,"stillReferenced":7,
                          "alreadyGone":0,"unlinkedBlobIds":[]}}
                """)));
  }

  @Test
  void anAbortedSweepReportsTheAbortEvenThoughSweepIsPresentAndZeroed() {
    // qits-artifacts answers an aborted run 200 with "aborted" set AND a "sweep" section — every
    // figure in it zero, because the run never took a census. Reading "sweep" before "aborted"
    // misreads this as a real outcome: "0 blobs unlinked, 0 B reclaimed" rather than the abort it
    // was.
    assertEquals(
        "aborted: the run was aborted before anything was deleted: pins.deployments unread",
        GcSummaries.artifactsSweep(
            json(
                """
                {"dryRun":false,
                 "aborted":"the run was aborted before anything was deleted: pins.deployments unread",
                 "sweep":{"blobsUnlinked":0,"bytesReclaimed":0,"withheldByGraceWindow":0,
                          "withheldBytes":0,"stillReferenced":0,"alreadyGone":0,
                          "unlinkedBlobIds":[]}}
                """)));
  }

  @Test
  void anAbortedSweepWithNoSweepSectionAtAllStillReportsTheAbort() {
    assertEquals(
        "aborted: pins.deployments unread",
        GcSummaries.artifactsSweep(json("{\"dryRun\":false,\"aborted\":\"pins.deployments unread\"}")));
  }

  @Test
  void aSweepThatRefusedATypeOrRepairedABrokenItemNamesThemAndReportsAProblem() {
    JsonNode body =
        json(
            """
            {"dryRun":false,"aborted":null,
             "types":[{"type":"ci-screenshots","error":"IllegalStateException: stub"},
                      {"type":"maven-packages","error":null},{"type":"npm-packages"}],
             "sweep":{"blobsUnlinked":3,"bytesReclaimed":3000},
             "warnings":[{"type":"maven-packages","repository":"maven","identity":"g:a:1",
                          "problem":"its pom could not be read (gone)","action":"kept"},
                         {"type":"oci-images","repository":"qits","identity":"app@sha256:1",
                          "problem":"the manifest cannot be read","action":"removed"}]}
            """);
    String problems =
        "1 type refused (ci-screenshots); 2 warnings: maven-packages g:a:1, oci-images app@sha256:1";
    assertEquals(problems, GcSummaries.artifactsSweepProblems(body));
    assertEquals("3 blobs unlinked, 3.0 kB reclaimed; " + problems, GcSummaries.artifactsSweep(body));
  }

  @Test
  void anAbortedSweepIsAProblemNamedByItsAbortAlone() {
    assertEquals(
        "aborted: pins.deployments unread",
        GcSummaries.artifactsSweepProblems(
            json(
                """
                {"aborted":"pins.deployments unread",
                 "types":[{"type":"docs","error":"pins.deployments unread"}]}
                """)));
  }

  @Test
  void aCleanSweepWithOrWithoutAWarningsFieldReportsNoProblem() {
    // The Java service and older Go ones send no "warnings"; the Go one omits it when empty.
    assertNull(
        GcSummaries.artifactsSweepProblems(
            json(
                """
                {"aborted":null,"types":[{"type":"docs","error":null}],
                 "sweep":{"blobsUnlinked":0,"bytesReclaimed":0}}
                """)));
    assertNull(GcSummaries.artifactsSweepProblems(json("{\"aborted\":null,\"warnings\":[]}")));
    assertNull(GcSummaries.artifactsSweepProblems(null));
  }

  @Test
  void thePlanNamesItsWarningsAndOnlyThemAreItsProblem() {
    JsonNode body =
        json(
            """
            {"summary":{"executable":true,"identitiesCondemned":2,"reclaimable":"1.0 kB"},
             "types":[{"type":"docs","error":"refused"}],
             "warnings":[{"type":"go-modules","identity":"m@v1.0.0"}]}
            """);
    assertEquals(
        "2 identities, 1.0 kB reclaimable, executable=true; 1 warning: go-modules m@v1.0.0",
        GcSummaries.artifactsPlan(body));
    assertEquals("1 warning: go-modules m@v1.0.0", GcSummaries.artifactsPlanProblems(body));
    assertNull(
        GcSummaries.artifactsPlanProblems(
            json("{\"summary\":{\"executable\":true},\"types\":[{\"error\":\"x\"}]}")));
  }

  @Test
  void manyWarningsAreCountedAndTheFirstFiveNamed() {
    StringBuilder warnings = new StringBuilder();
    for (int i = 1; i <= 7; i++) {
      warnings.append(i == 1 ? "" : ",").append("{\"type\":\"npm-packages\",\"identity\":\"p@").append(i).append("\"}");
    }
    assertEquals(
        "7 warnings: npm-packages p@1, npm-packages p@2, npm-packages p@3, npm-packages p@4,"
            + " npm-packages p@5, …",
        GcSummaries.artifactsPlanProblems(json("{\"warnings\":[" + warnings + "]}")));
  }

  @Test
  void anArtifactsSweepAnswerThisReaderDoesNotRecogniseIsStillASentence() {
    assertEquals("no sweep outcome in the answer", GcSummaries.artifactsSweep(null));
    assertEquals(
        "no sweep outcome in the answer",
        GcSummaries.artifactsSweep(json("{\"message\":\"never ran\"}")));
  }

  @Test
  void theClaimsReadCountsClaimsAndTheApplicationsHoldingThem() {
    assertEquals(
        "3 service-client claims across 2 applications",
        GcSummaries.idpClientClaims(
            json(
                """
                {"claims":[
                  {"clientId":"dev-qits-ci","applicationName":"qits-ci","environmentName":"dev",
                   "createdAt":"2026-09-01T00:00:00Z"},
                  {"clientId":"prod-qits-ci","applicationName":"qits-ci","environmentName":"prod",
                   "createdAt":"2026-09-01T00:00:00Z"},
                  {"clientId":"dev-qits-orchestrator","applicationName":"qits-orchestrator",
                   "environmentName":"dev","createdAt":"2026-09-02T00:00:00Z"}]}
                """)));
    assertEquals(
        "1 service-client claim across 1 application",
        GcSummaries.idpClientClaims(
            json("{\"claims\":[{\"clientId\":\"a\",\"applicationName\":\"qits-a\"}]}")));
  }

  @Test
  void aClaimsAnswerWithNoClaimsInItIsStillASentence() {
    assertEquals(
        "0 service-client claims across 0 applications", GcSummaries.idpClientClaims(null));
    assertEquals(
        "0 service-client claims across 0 applications",
        GcSummaries.idpClientClaims(json("{\"message\":\"nope\"}")));
  }

  @Test
  void theServiceClientSweepNamesWhatItRemovedAndCountsWhatItKeptByReason() {
    assertEquals(
        "removed 2 service clients (dev-qits-old, dev-qits-gone); kept 3 (claimed 1, grace 1,"
            + " caller 1)",
        GcSummaries.idpServiceClients(
            json(
                """
                {"dryRun":false,
                 "removed":[
                   {"clientId":"dev-qits-old","createdAt":"2026-08-01T00:00:00Z",
                    "createdBy":"qits-deployments","reason":"unclaimed"},
                   {"clientId":"dev-qits-gone","createdAt":"2026-08-02T00:00:00Z",
                    "createdBy":"qits-deployments","reason":"unclaimed"}],
                 "kept":[
                   {"clientId":"dev-qits-ci","createdAt":"2026-08-01T00:00:00Z",
                    "createdBy":"qits-deployments","reason":"claimed"},
                   {"clientId":"dev-qits-new","createdAt":"2026-10-03T00:00:00Z",
                    "createdBy":"qits-deployments","reason":"grace"},
                   {"clientId":"dev-qits-orchestrator","createdAt":"2026-08-01T00:00:00Z",
                    "createdBy":"qits-deployments","reason":"caller"}],
                 "keptCounts":{"claimed":1,"grace":1,"caller":1}}
                """)));
  }

  @Test
  void theServiceClientSweepOnADryRunSaysWouldRemoveAndNamesAtMostFive() {
    assertEquals(
        "would remove 7 service clients (c1, c2, c3, c4, c5, …); kept 0 (claimed 0, grace 0,"
            + " caller 0)",
        GcSummaries.idpServiceClients(
            json(
                """
                {"dryRun":true,
                 "removed":[{"clientId":"c1"},{"clientId":"c2"},{"clientId":"c3"},
                            {"clientId":"c4"},{"clientId":"c5"},{"clientId":"c6"},
                            {"clientId":"c7"}],
                 "kept":[],"keptCounts":{"claimed":0,"grace":0,"caller":0}}
                """)));
    assertEquals(
        "would remove 1 service client (c1); kept 2 (claimed 2, grace 0, caller 0)",
        GcSummaries.idpServiceClients(
            json(
                """
                {"dryRun":true,"removed":[{"clientId":"c1"}],
                 "kept":[{"clientId":"k1"},{"clientId":"k2"}],
                 "keptCounts":{"claimed":2,"grace":0,"caller":0}}
                """)));
  }

  @Test
  void aServiceClientAnswerThisReaderDoesNotRecogniseIsStillASentence() {
    assertEquals("no service-client report in the answer", GcSummaries.idpServiceClients(null));
    assertEquals(
        "removed 0 service clients; kept 0 (claimed 0, grace 0, caller 0)",
        GcSummaries.idpServiceClients(json("{\"message\":\"never swept\"}")));
  }

  @Test
  void theVolumeCollectionCountsByThePeersOwnReasonsOutOfWhatItExamined() {
    // qits-3711/qits-3713: the lists alone said "125 kept" and nothing about why.
    assertEquals(
        "4 volumes removed (anonymous 4), 125 kept (too-young 3, unmanaged 120, live-row 2)"
            + " of 129 examined",
        GcSummaries.volumes(
            json(
                """
                {"dryRun":false,"examined":129,
                 "removedByReason":{"anonymous":4},
                 "keptByReason":{"too-young":3,"unmanaged":120,"live-row":2},
                 "removed":[{"name":"a","reason":"anonymous"}],
                 "kept":[],"failed":[]}
                """)));
  }

  @Test
  void aVolumeCollectionWithNothingToCountByReasonSaysSoWithoutParentheses() {
    assertEquals(
        "0 volumes removed, 2 kept (unmanaged 2) of 2 examined",
        GcSummaries.volumes(
            json(
                """
                {"examined":2,"removedByReason":{},"keptByReason":{"unmanaged":2},
                 "removed":[],"kept":[{"name":"x"},{"name":"y"}]}
                """)));
  }

  @Test
  void anOlderContainersAnswerWithOnlyTheListsIsCountedByTheirLengths() {
    assertEquals(
        "2 volumes removed, 1 kept",
        GcSummaries.volumes(
            json(
                """
                {"dryRun":false,"removed":[{"name":"a"},{"name":"b"}],"kept":[{"name":"c"}],
                 "failed":[]}
                """)));
    assertEquals("0 volumes removed, 0 kept", GcSummaries.volumes(json("{\"message\":\"x\"}")));
    assertEquals("no volume figures in the answer", GcSummaries.volumes(null));
  }

  @Test
  void theMirrorImagePinsAreCountedAndNothingMore() {
    assertEquals(
        "2 image pins — what qits-mirror keeps its mirrored tags by",
        GcSummaries.mirrorImagePins(
            json(
                """
                [{"name":"hub/library/postgres","version":"18.4"},
                 {"name":"node","version":"24-alpine"}]
                """)));
    assertEquals(
        "0 image pins — what qits-mirror keeps its mirrored tags by",
        GcSummaries.mirrorImagePins(json("{\"message\":\"not an array\"}")));
    assertEquals(
        "0 image pins — what qits-mirror keeps its mirrored tags by",
        GcSummaries.mirrorImagePins(null));
  }

  private static final String MIRROR_TYPES =
      """
      "types":[
        {"type":"npm-proxy","condemned":2,"deleted":2,"kept":5,"pinned":0,"errors":[],"failure":null},
        {"type":"oci-mirror","condemned":3,"deleted":2,"kept":9,"pinned":7,
         "errors":["hub/library/x:1 could not be deleted"],"failure":null},
        {"type":"maven-proxy","condemned":0,"deleted":0,"kept":0,"pinned":0,"errors":[],
         "failure":"the store would not answer"}]
      """;

  @Test
  void theMirrorSweepSumsTheMirrorsOwnPerTypeFiguresAndSaysWhatJudgedTheTags() {
    assertEquals(
        "deleted 4 cached entries, kept 14 (7 pinned) across 3 cache types; 6 blobs unlinked,"
            + " 1.2 GB reclaimed; tags judged by 31 image pins; 1 error; failed: maven-proxy",
        GcSummaries.mirrorSweep(
            json(
                "{\"dryRun\":false,\"pins\":{\"supplied\":true,\"images\":31},"
                    + MIRROR_TYPES
                    + ",\"blobs\":{\"unlinked\":6,\"reclaimedBytes\":1200000000,"
                    + "\"reclaimable\":9,\"reclaimableBytes\":2000000000}}")));
  }

  @Test
  void aDryMirrorSweepCountsWhatIsCondemnedAndWhatIsReclaimable() {
    assertEquals(
        "would delete 5 cached entries, kept 14 (7 pinned) across 3 cache types; 9 blobs"
            + " reclaimable (2.0 GB); tags judged by the mirror's own window, no image pins; 1"
            + " error; failed: maven-proxy",
        GcSummaries.mirrorSweep(
            json(
                "{\"dryRun\":true,\"pins\":{\"supplied\":false,\"images\":0},"
                    + MIRROR_TYPES
                    + ",\"blobs\":{\"unlinked\":0,\"reclaimedBytes\":0,"
                    + "\"reclaimable\":9,\"reclaimableBytes\":2000000000}}")));
  }

  @Test
  void aMirrorSweepAnswerWithNothingInItReadsAsZeroesRatherThanFailing() {
    assertEquals("no mirror sweep report in the answer", GcSummaries.mirrorSweep(null));
    assertEquals(
        "deleted 0 cached entries, kept 0 (0 pinned) across 0 cache types; 0 blobs unlinked, 0 B"
            + " reclaimed; tags judged by the mirror's own window, no image pins; 0 errors",
        GcSummaries.mirrorSweep(json("{\"nope\":1}")));
  }

  // --- the toggles retirement (qits-2703) ----------------------------------------------------------

  @Test
  void aRetirementReportIsQuotedNeverReJudged() {
    assertEquals(
        "filed 2 removal tickets (toggles-smoke qits-2799, old-banner qits-2800); kept 3; dropped 1;"
            + " 2 toggles used by a deployed pact; 1 failed",
        GcSummaries.togglesRetirement(
            json(
                "{\"dryRun\":false,\"used\":[\"a\",\"b\"],"
                    + "\"filed\":[{\"slug\":\"toggles-smoke\",\"ticket\":\"qits-2799\"},"
                    + "{\"slug\":\"old-banner\",\"ticket\":\"qits-2800\"}],"
                    + "\"kept\":[{},{},{}],\"dropped\":[{}],"
                    + "\"failed\":[{\"slug\":\"x\",\"error\":\"projects 503\"}]}")));
  }

  @Test
  void aDryRetirementReportSaysWhatItWouldFileAndDrop() {
    assertEquals(
        "would file 1 removal ticket (toggles-smoke); kept 0; would drop 0; 0 toggles used by a"
            + " deployed pact; 0 failed",
        GcSummaries.togglesRetirement(
            json(
                "{\"dryRun\":true,\"used\":[],\"filed\":[{\"slug\":\"toggles-smoke\","
                    + "\"ticket\":null}],\"kept\":[],\"dropped\":[],\"failed\":[]}")));
  }

  @Test
  void aRetirementAnswerWithNothingInItReadsAsZeroes() {
    assertEquals("no retirement report in the answer", GcSummaries.togglesRetirement(null));
    assertEquals(
        "filed 0 removal tickets; kept 0; dropped 0; 0 toggles used by a deployed pact; 0 failed",
        GcSummaries.togglesRetirement(json("{\"nope\":1}")));
  }
}

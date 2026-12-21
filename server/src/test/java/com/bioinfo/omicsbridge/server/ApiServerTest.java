/*
 * Copyright 2026 Maxime Ethier - Consultant en Bioinformatique/Biocomputing Consultant
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.bioinfo.omicsbridge.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.bioinfo.omicsbridge.example.WarburgStudy;
import com.bioinfo.omicsbridge.service.OmicsBridgeService;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;

/** Every route and every refusal of the API. */
class ApiServerTest {

    private static final String JSON = "application/json";
    private static final String TEXT = "text/plain";
    private static final String SETTINGS =
            "{\"maxAdjustedP\":0.05,\"minAbsLog2FoldChange\":1,"
                    + "\"background\":\"MEASURED\",\"hubLimit\":150}";

    private final MutableClock clock = new MutableClock();
    private final WorkspaceStore store = new WorkspaceStore(clock);
    private final HttpClient client = HttpClient.newHttpClient();
    private HttpServer server;
    private String root;

    @BeforeEach
    void start() throws Exception {
        server = ApiServer.create("127.0.0.1", 0, new OmicsBridgeService(), store);
        server.start();
        root = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void unknownRoutesAndMethodsAreRefused() throws Exception {
        assertEquals(200, send("GET", "/api/health", null, null));
        assertEquals(200, send("GET", "/api/examples", null, null));
        assertEquals(204, send("OPTIONS", "/api/health", null, null));
        assertEquals(404, send("POST", "/api/health", null, null));
        assertEquals(404, send("POST", "/api/examples", null, null));
        assertEquals(404, send("GET", "/api/workspaces", null, null));
        assertEquals(404, send("GET", "/api/workspaces/", null, null));
        assertEquals(404, send("GET", "/nope", null, null));
        String id = example();
        String base = "/api/workspaces/" + id;
        assertEquals(405, send("PUT", base, JSON, "{}"));
        assertEquals(404, send("GET", base + "/nope", null, null));
        assertEquals(404, send("GET", base + "/export/extra", null, null));
        assertEquals(405, send("GET", base + "/settings", null, null));
        assertEquals(405, send("GET", base + "/genes", null, null));
        assertEquals(405, send("PUT", base + "/export", JSON, "{}"));
        assertEquals(405, send("POST", base + "/report", JSON, "{}"));
        assertEquals(204, send("DELETE", base, null, null));
        assertEquals(404, send("GET", base, null, null));
    }

    @Test
    void workspacesOpenEmptyOrWithTheExample() throws Exception {
        assertEquals(201, send("POST", "/api/workspaces", null, null));
        assertEquals(201, send("POST", "/api/workspaces", JSON, ""));
        assertEquals(201, send("POST", "/api/workspaces", JSON, "{}"));
        assertEquals(201, send("POST", "/api/workspaces", JSON, "{\"example\":\" \"}"));
        assertEquals(400, send("POST", "/api/workspaces", JSON, "{\"example\":\"x\"}"));
        assertEquals(400, send("POST", "/api/workspaces", JSON, "{"));
        assertEquals(400, send("POST", "/api/workspaces", JSON, " ".repeat(64 * 1024 + 1)));
        String padded = "{\"example\":\" " + WarburgStudy.ID + " \"}";
        assertEquals(201, send("POST", "/api/workspaces", JSON, padded));
    }

    @Test
    void tablesSettingsExportsAndReportsFollowTheWorkspace() throws Exception {
        String empty = idIn("{}");
        String base = "/api/workspaces/" + empty;
        assertEquals(400, send("GET", base + "/export", null, null));
        assertEquals(400, send("GET", base + "/report", null, null));
        assertEquals(200, send("PUT", base + "/settings", JSON, SETTINGS));
        assertEquals(400, send("PUT", base + "/settings", JSON, "{"));
        assertEquals(400, send("PUT", base + "/settings", JSON, "{\"maxAdjustedP\":2}"));
        assertEquals(200, send("PUT", base + "/genes?name=g.tsv", TEXT, WarburgStudy.genesText()));
        assertEquals(200, send("PUT", base + "/metabolites", TEXT, WarburgStudy.metabolitesText()));
        assertEquals(400, send("PUT", base + "/genes", TEXT, ""));
        assertEquals(400, send("PUT", base + "/metabolites", TEXT, "a\tb\nx\ty\n"));
        assertEquals(200, send("GET", base + "/export?table=crossroads", null, null));
        assertEquals(200, send("GET", base + "/export?table", null, null));
        assertEquals(200, send("GET", base + "/report?language=fr&title=Run", null, null));
        assertEquals(200, send("GET", base + "/report?%20", null, null));
        assertEquals(200, send("GET", base + "/report?", null, null));
    }

    @Test
    void anUnexpectedFailureBecomesAPlainError() throws Exception {
        HttpServer broken = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        broken.createContext("/", new ApiHandler(new OmicsBridgeService(), null, "test"));
        broken.start();
        try {
            String url = "http://127.0.0.1:" + broken.getAddress().getPort() + "/api/workspaces/x";
            HttpResponse<String> response =
                    client.send(
                            HttpRequest.newBuilder(URI.create(url)).build(),
                            HttpResponse.BodyHandlers.ofString());
            assertEquals(500, response.statusCode());
            assertFalse(response.body().contains("Exception"));
        } finally {
            broken.stop(0);
        }
    }

    @Test
    void workspacesExpireAfterHalfAnHour() throws Exception {
        Workspace first = store.create();
        assertEquals(clock.millis(), store.now());
        clock.plus(Duration.ofMinutes(31));
        store.create();
        ApiException missing = assertThrows(ApiException.class, () -> store.require(first.id()));
        assertEquals(404, missing.status());
        Workspace fresh = store.create();
        clock.plus(Duration.ofMinutes(31));
        ApiException expired = assertThrows(ApiException.class, () -> store.require(fresh.id()));
        assertEquals(410, expired.status());
        store.delete("absent");
        Method query = ApiHandler.class.getDeclaredMethod("query", String.class);
        query.setAccessible(true);
        assertEquals(Map.of(), query.invoke(null, new Object[] {null}));
        assertEquals(Map.of(), query.invoke(null, ""));
        assertEquals(Map.of(), query.invoke(null, "  "));
        assertEquals(400, ApiException.invalid("C", "m").status());
        assertEquals("METHOD", ApiException.method("no").code());
        assertEquals(7, ApiException.table("BAD_NUMBER", "m", 7).line());
    }

    @Test
    void changingTheStudyOrTheSettingsClearsTheCachedAnalysis() {
        Workspace workspace = store.create();
        workspace.study(WarburgStudy.study());
        assertNull(workspace.analysis());
        workspace.analysis(
                new OmicsBridgeService().analyze(workspace.study(), workspace.settings()));
        assertFalse(workspace.analysis() == null);
        workspace.settings(workspace.settings());
        assertNull(workspace.analysis());
        assertFalse(ApiServer.version().isBlank());
    }

    private int send(String method, String path, String type, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(root + path));
        if (type != null) {
            builder.header("Content-Type", type);
        }
        builder.method(
                method,
                body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    private String example() throws Exception {
        return idIn("{\"example\":\"" + WarburgStudy.ID + "\"}");
    }

    private String idIn(String json) throws Exception {
        HttpRequest request =
                HttpRequest.newBuilder(URI.create(root + "/api/workspaces"))
                        .header("Content-Type", JSON)
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build();
        String text = client.send(request, HttpResponse.BodyHandlers.ofString()).body();
        int at = text.indexOf("\"id\":\"");
        return text.substring(at + 6, text.indexOf('"', at + 6));
    }

    /** A clock the test can move forward. */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }

        private void plus(Duration duration) {
            now = now.plus(duration);
        }
    }
}

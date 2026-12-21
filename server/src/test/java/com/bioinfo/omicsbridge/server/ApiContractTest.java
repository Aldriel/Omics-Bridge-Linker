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
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bioinfo.omicsbridge.example.WarburgStudy;
import com.bioinfo.omicsbridge.service.OmicsBridgeService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;

/** What the web client relies on: the JSON shapes, the headers and the error codes. */
class ApiContractTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String JSON_TYPE = "application/json";
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static HttpServer server;
    private static String root;

    @BeforeAll
    static void start() throws Exception {
        server =
                ApiServer.create(
                        "127.0.0.1",
                        0,
                        new OmicsBridgeService(),
                        new WorkspaceStore(Clock.systemUTC()));
        server.start();
        root = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    @Test
    void healthNamesTheApplicationAndItsVersion() throws Exception {
        JsonNode body = json(get("/api/health"));
        assertEquals("ok", body.get("status").asText());
        assertEquals("Omics-Bridge Linker", body.get("name").asText());
        assertFalse(body.get("version").asText().isBlank());
    }

    @Test
    void everyAnswerAllowsTheBrowserClient() throws Exception {
        HttpResponse<byte[]> response = get("/api/health");
        assertEquals("*", response.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("json"));
    }

    @Test
    void theExampleIsAdvertisedAsSimulated() throws Exception {
        JsonNode example = json(get("/api/examples")).get("examples").get(0);
        assertEquals(WarburgStudy.ID, example.get("id").asText());
        assertEquals(WarburgStudy.GENES_FILE, example.get("genesFile").asText());
        assertEquals(WarburgStudy.METABOLITES_FILE, example.get("metabolitesFile").asText());
        assertTrue(example.get("simulated").asBoolean());
    }

    @Test
    void theExampleTellsTheWarburgStory() throws Exception {
        JsonNode workspace = json(openExample());
        assertTrue(workspace.get("simulated").asBoolean());
        assertEquals(WarburgStudy.GENES_FILE, workspace.get("genesFile").asText());
        JsonNode settings = workspace.get("settings");
        assertEquals(0.05, settings.get("maxAdjustedP").asDouble(), 1e-9);
        assertEquals(1.0, settings.get("minAbsLog2FoldChange").asDouble(), 1e-9);
        assertEquals("REACTOME", settings.get("background").asText());
        assertEquals(150, settings.get("hubLimit").asInt());
        JsonNode analysis = workspace.get("analysis");
        assertEquals("OK", analysis.get("status").asText());
        assertTrue(analysis.get("genes").get("mapped").asInt() > 0);
        assertTrue(analysis.get("metabolites").get("unmappedCount").asInt() > 0);
        JsonNode top = analysis.get("pathways").get(0);
        for (String field : new String[] {"id", "name", "geneHits", "metaboliteHits", "p", "q"}) {
            assertTrue(top.has(field), field);
        }
        JsonNode crossroad = analysis.get("crossroads").get(0);
        assertEquals("R-HSA-70510", crossroad.get("reactionId").asText());
        assertTrue(crossroad.get("related").isArray());
        assertTrue(crossroad.get("genes").get(0).has("log2FoldChange"));
        JsonNode network = analysis.get("network");
        assertTrue(network.get("nodes").size() > 0);
        assertTrue(network.get("edges").get(0).has("participant"));
    }

    @Test
    void anEmptyWorkspaceHasNoAnalysisYet() throws Exception {
        HttpResponse<byte[]> response = post("/api/workspaces", JSON_TYPE, "{}");
        assertEquals(201, response.statusCode());
        JsonNode body = json(response);
        assertTrue(body.get("analysis").isNull());
        assertEquals("", body.get("genesFile").asText());
        JsonNode again = json(get("/api/workspaces/" + body.get("id").asText()));
        assertEquals(body.get("id").asText(), again.get("id").asText());
        assertTrue(again.get("analysis").isNull());
    }

    @Test
    void anUploadedTableKeepsItsDecodedNameAndClearsTheSimulatedFlag() throws Exception {
        String id = json(openExample()).get("id").asText();
        HttpResponse<byte[]> response =
                send(
                        "PUT",
                        "/api/workspaces/" + id + "/genes?name=tumour%20vs%20normal.tsv",
                        "text/plain",
                        WarburgStudy.genesText());
        JsonNode body = json(response);
        assertEquals("tumour vs normal.tsv", body.get("genesFile").asText());
        assertFalse(body.get("simulated").asBoolean());
    }

    @Test
    void stricterSettingsKeepFewerDifferentialFeatures() throws Exception {
        JsonNode lenient = json(openExample());
        String id = lenient.get("id").asText();
        JsonNode strict =
                json(
                        send(
                                "PUT",
                                "/api/workspaces/" + id + "/settings",
                                JSON_TYPE,
                                "{\"maxAdjustedP\":0.001,\"minAbsLog2FoldChange\":3,"
                                        + "\"background\":\"MEASURED\",\"hubLimit\":50}"));
        assertEquals("MEASURED", strict.get("settings").get("background").asText());
        assertTrue(
                strict.get("analysis").get("differential").size()
                        < lenient.get("analysis").get("differential").size());
    }

    @ParameterizedTest(name = "{0} is refused with {1}")
    @CsvSource(
            delimiter = '|',
            value = {
                "{\"maxAdjustedP\":0,\"minAbsLog2FoldChange\":1,\"hubLimit\":150}|P_VALUE",
                "{\"maxAdjustedP\":0.05,\"minAbsLog2FoldChange\":50,\"hubLimit\":150}|FOLD_CHANGE",
                "{\"maxAdjustedP\":0.05,\"minAbsLog2FoldChange\":1,\"hubLimit\":0}|HUB_LIMIT",
                "[1|JSON"
            })
    void outOfRangeSettingsNameTheField(String body, String code) throws Exception {
        String id = json(openExample()).get("id").asText();
        HttpResponse<byte[]> response =
                send("PUT", "/api/workspaces/" + id + "/settings", JSON_TYPE, body);
        assertEquals(400, response.statusCode());
        assertEquals(code, json(response).get("code").asText());
    }

    @Test
    void anUnreadableTableReturnsTheCodeAndTheLine() throws Exception {
        String id = json(openExample()).get("id").asText();
        HttpResponse<byte[]> response =
                send(
                        "PUT",
                        "/api/workspaces/" + id + "/metabolites?name=bad.csv",
                        "text/plain",
                        "id,log2FC,padj\nlactate,2.1,0.01\npyruvate,abc,0.02\n");
        assertEquals(400, response.statusCode());
        JsonNode body = json(response);
        assertEquals("BAD_NUMBER", body.get("code").asText());
        assertEquals(3, body.get("line").asInt());
        assertFalse(body.get("message").asText().contains("Exception"));
    }

    @Test
    void bothTablesDownloadAsTabSeparatedText() throws Exception {
        JsonNode workspace = json(openExample());
        String base = "/api/workspaces/" + workspace.get("id").asText() + "/export?table=";
        HttpResponse<byte[]> pathways = get(base + "pathways");
        assertTrue(pathways.headers().firstValue("Content-Type").orElse("").contains("tab"));
        String[] lines = new String(pathways.body(), StandardCharsets.UTF_8).split("\n");
        assertEquals(1 + workspace.get("analysis").get("pathways").size(), lines.length);
        assertTrue(lines[0].startsWith("pathway_id\t"));
        String crossroads = new String(get(base + "CROSSROADS").body(), StandardCharsets.UTF_8);
        assertTrue(crossroads.contains("R-HSA-70510"));
    }

    @Test
    void theReportIsAnAttachedPdf() throws Exception {
        String id = json(openExample()).get("id").asText();
        HttpResponse<byte[]> response =
                get("/api/workspaces/" + id + "/report?language=fr&title=Hypoxie%207");
        assertEquals("application/pdf", response.headers().firstValue("Content-Type").get());
        String disposition = response.headers().firstValue("Content-Disposition").orElse("");
        assertTrue(disposition.startsWith("attachment"));
        assertEquals("%PDF-", new String(response.body(), 0, 5, StandardCharsets.US_ASCII));
    }

    @Test
    void anOversizedTableIsRefused() throws Exception {
        String id = json(openExample()).get("id").asText();
        byte[] big = new byte[ApiHandler.MAX_UPLOAD_BYTES + 1];
        HttpRequest request =
                HttpRequest.newBuilder(URI.create(root + "/api/workspaces/" + id + "/genes"))
                        .header("Content-Type", "text/plain")
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(big))
                        .build();
        HttpResponse<byte[]> response =
                CLIENT.send(request, HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(400, response.statusCode());
        assertEquals("TOO_LARGE", json(response).get("code").asText());
    }

    @Test
    void anUnknownWorkspaceIsNotFound() throws Exception {
        HttpResponse<byte[]> response = get("/api/workspaces/does-not-exist");
        assertEquals(404, response.statusCode());
        assertFalse(json(response).get("code").asText().isBlank());
    }

    private static HttpResponse<byte[]> openExample() throws Exception {
        String body = "{\"example\":\"" + WarburgStudy.ID + "\"}";
        return post("/api/workspaces", JSON_TYPE, body);
    }

    private static HttpResponse<byte[]> get(String path) throws Exception {
        return send("GET", path, null, null);
    }

    private static HttpResponse<byte[]> post(String path, String type, String body)
            throws Exception {
        return send("POST", path, type, body);
    }

    private static HttpResponse<byte[]> send(String method, String path, String type, String body)
            throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(root + path));
        if (type != null) {
            builder.header("Content-Type", type);
        }
        builder.method(
                method,
                body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        return CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private static JsonNode json(HttpResponse<byte[]> response) throws Exception {
        return JSON.readTree(response.body());
    }
}

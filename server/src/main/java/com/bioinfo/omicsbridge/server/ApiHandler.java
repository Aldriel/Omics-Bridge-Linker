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

import com.bioinfo.omicsbridge.example.WarburgStudy;
import com.bioinfo.omicsbridge.model.AnalysisSettings;
import com.bioinfo.omicsbridge.model.Language;
import com.bioinfo.omicsbridge.parse.ParseException;
import com.bioinfo.omicsbridge.report.PdfReportWriter;
import com.bioinfo.omicsbridge.report.ResultTableWriter;
import com.bioinfo.omicsbridge.service.Analysis;
import com.bioinfo.omicsbridge.service.OmicsBridgeService;
import com.bioinfo.omicsbridge.service.Study;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Routes of the REST API.
 *
 * <pre>
 * GET    /api/health
 * GET    /api/examples
 * POST   /api/workspaces                       {} or {"example": "warburg-hypoxia"}
 * GET    /api/workspaces/{id}
 * DELETE /api/workspaces/{id}
 * PUT    /api/workspaces/{id}/genes?name=…        the gene table, as text
 * PUT    /api/workspaces/{id}/metabolites?name=…  the metabolite table, as text
 * PUT    /api/workspaces/{id}/settings            AnalysisSettings as JSON
 * GET    /api/workspaces/{id}/export?table=pathways|crossroads
 * GET    /api/workspaces/{id}/report?language=fr&amp;title=…
 * </pre>
 *
 * Tables are held only in the workspace store.
 */
public final class ApiHandler implements HttpHandler {

    /** Largest accepted table. A full transcriptome in DESeq2 format is about 6 MB. */
    public static final int MAX_UPLOAD_BYTES = 20 * 1024 * 1024;

    private static final int MAX_JSON = 64 * 1024;

    private final OmicsBridgeService service;
    private final WorkspaceStore store;
    private final String version;
    private final ObjectMapper json = new ObjectMapper();

    /**
     * Creates the handler.
     *
     * @param service integration pipeline
     * @param store workspaces
     * @param version application version
     */
    public ApiHandler(OmicsBridgeService service, WorkspaceStore store, String version) {
        this.service = service;
        this.store = store;
        this.version = version;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders()
                    .set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                send(exchange, 204, new byte[0], "text/plain");
                return;
            }
            route(exchange);
        } catch (ApiException e) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("code", e.code());
            body.put("message", e.getMessage());
            if (e.line() > 0) {
                body.put("line", e.line());
            }
            sendJson(exchange, e.status(), body);
        } catch (RuntimeException e) {
            sendJson(exchange, 500, Map.of("code", "ERROR", "message", "The request failed."));
        }
    }

    private void route(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();
        if ("/api/health".equals(path) && "GET".equals(method)) {
            sendJson(
                    exchange,
                    200,
                    Map.of("status", "ok", "name", "Omics-Bridge Linker", "version", version));
            return;
        }
        if ("/api/examples".equals(path) && "GET".equals(method)) {
            sendJson(exchange, 200, Map.of("examples", List.of(example())));
            return;
        }
        if ("/api/workspaces".equals(path) && "POST".equals(method)) {
            sendJson(exchange, 201, view(open(exchange)));
            return;
        }
        if (!path.startsWith("/api/workspaces/")) {
            throw ApiException.notFound("Unknown route.");
        }
        String[] parts = path.substring("/api/workspaces/".length()).split("/");
        if (parts[0].isBlank()) {
            throw ApiException.notFound("Unknown route.");
        }
        if (parts.length == 1) {
            workspace(exchange, method, parts[0]);
            return;
        }
        if (parts.length == 2) {
            action(exchange, method, store.require(parts[0]), parts[1]);
            return;
        }
        throw ApiException.notFound("Unknown route.");
    }

    private void workspace(HttpExchange exchange, String method, String id) throws IOException {
        if ("GET".equals(method)) {
            sendJson(exchange, 200, view(store.require(id)));
        } else if ("DELETE".equals(method)) {
            store.delete(id);
            send(exchange, 204, new byte[0], "text/plain");
        } else {
            throw ApiException.method("Use GET or DELETE on a workspace.");
        }
    }

    private void action(HttpExchange exchange, String method, Workspace workspace, String action)
            throws IOException {
        boolean put = "PUT".equals(method);
        boolean get = "GET".equals(method);
        switch (action) {
            case "genes", "metabolites" -> {
                requireMethod(put, "Send the table with PUT.");
                upload(exchange, workspace, "genes".equals(action));
                sendJson(exchange, 200, view(workspace));
            }
            case "settings" -> {
                requireMethod(put, "Use PUT for the settings.");
                workspace.settings(readSettings(read(exchange, MAX_JSON)));
                sendJson(exchange, 200, view(workspace));
            }
            case "export" -> {
                requireMethod(get, "Use GET for the export.");
                Map<String, String> query = query(exchange.getRequestURI().getRawQuery());
                ResultTableWriter.Table table = ResultTableWriter.Table.parse(query.get("table"));
                send(
                        exchange,
                        200,
                        ResultTableWriter.write(required(workspace), table),
                        "text/tab-separated-values; charset=utf-8");
            }
            case "report" -> {
                requireMethod(get, "Use GET for the report.");
                Map<String, String> query = query(exchange.getRequestURI().getRawQuery());
                byte[] pdf =
                        PdfReportWriter.write(
                                required(workspace),
                                Language.parse(query.get("language")),
                                query.get("title"));
                exchange.getResponseHeaders()
                        .set("Content-Disposition", "attachment; filename=\"Omics-Bridge.pdf\"");
                send(exchange, 200, pdf, "application/pdf");
            }
            default -> throw ApiException.notFound("Unknown route.");
        }
    }

    private static void requireMethod(boolean allowed, String message) {
        if (!allowed) {
            throw ApiException.method(message);
        }
    }

    private void upload(HttpExchange exchange, Workspace workspace, boolean genes)
            throws IOException {
        String text = new String(read(exchange, MAX_UPLOAD_BYTES), StandardCharsets.UTF_8);
        String fallback = genes ? "genes.tsv" : "metabolites.tsv";
        String name =
                query(exchange.getRequestURI().getRawQuery()).getOrDefault("name", fallback);
        try {
            service.read(text);
        } catch (ParseException e) {
            throw ApiException.table(e.code().name(), e.getMessage(), e.line());
        }
        Study study = workspace.study();
        workspace.study(genes ? study.withGenes(name, text) : study.withMetabolites(name, text));
    }

    private Workspace open(HttpExchange exchange) throws IOException {
        byte[] body = read(exchange, MAX_JSON);
        Workspace workspace = store.create();
        if (body.length == 0) {
            return workspace;
        }
        JsonNode example = readTree(body).get("example");
        if (example == null || example.asText().isBlank()) {
            return workspace;
        }
        if (!WarburgStudy.ID.equals(example.asText().trim())) {
            throw ApiException.invalid("UNKNOWN_EXAMPLE", "Unknown example.");
        }
        workspace.study(WarburgStudy.study());
        return workspace;
    }

    /** The analysis of a workspace, computed once per change. */
    private Analysis analysis(Workspace workspace) {
        if (!workspace.study().hasTable()) {
            return null;
        }
        if (workspace.analysis() == null) {
            workspace.analysis(service.analyze(workspace.study(), workspace.settings()));
        }
        return workspace.analysis();
    }

    private Analysis required(Workspace workspace) {
        Analysis analysis = analysis(workspace);
        if (analysis == null) {
            throw ApiException.invalid("NO_TABLE", "Open a table first.");
        }
        return analysis;
    }

    private AnalysisSettings readSettings(byte[] body) {
        try {
            return json.readValue(body, AnalysisSettings.class);
        } catch (IOException e) {
            if (e.getCause() instanceof IllegalArgumentException cause) {
                throw ApiException.invalid(cause.getMessage(), "The settings are out of range.");
            }
            throw ApiException.invalid("JSON", "The settings are not valid JSON.");
        }
    }

    private JsonNode readTree(byte[] body) {
        try {
            return json.readTree(body);
        } catch (IOException e) {
            throw ApiException.invalid("JSON", "The request is not valid JSON.");
        }
    }

    private static Map<String, String> query(String raw) {
        Map<String, String> values = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return values;
        }
        for (String part : raw.split("&")) {
            int eq = part.indexOf('=');
            if (eq < 0) {
                values.put(decode(part), "");
            } else {
                values.put(decode(part.substring(0, eq)), decode(part.substring(eq + 1)));
            }
        }
        return values;
    }

    private static String decode(String text) {
        return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }

    private static Map<String, Object> example() {
        Map<String, Object> example = new LinkedHashMap<>();
        example.put("id", WarburgStudy.ID);
        example.put("genesFile", WarburgStudy.GENES_FILE);
        example.put("metabolitesFile", WarburgStudy.METABOLITES_FILE);
        example.put("simulated", true);
        return example;
    }

    private Map<String, Object> view(Workspace workspace) {
        Study study = workspace.study();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", workspace.id());
        body.put("genesFile", study.genesText() == null ? "" : study.genesFile());
        body.put("metabolitesFile", study.metabolitesText() == null ? "" : study.metabolitesFile());
        body.put("simulated", study.simulated());
        body.put("settings", workspace.settings());
        body.put("analysis", analysis(workspace));
        return body;
    }

    private static byte[] read(HttpExchange exchange, int limit) throws IOException {
        try (InputStream in = exchange.getRequestBody()) {
            byte[] body = in.readNBytes(limit + 1);
            if (body.length > limit) {
                throw ApiException.invalid("TOO_LARGE", "The file is too large.");
            }
            return body;
        }
    }

    private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        send(exchange, status, json.writeValueAsBytes(body), "application/json");
    }

    private static void send(HttpExchange exchange, int status, byte[] body, String type)
            throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("Content-Security-Policy", "default-src 'none'");
        exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
        exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
        exchange.sendResponseHeaders(status, status == 204 ? -1 : body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}

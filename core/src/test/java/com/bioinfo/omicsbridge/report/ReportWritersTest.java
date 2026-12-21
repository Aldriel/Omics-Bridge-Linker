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

package com.bioinfo.omicsbridge.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bioinfo.omicsbridge.analysis.Agreement;
import com.bioinfo.omicsbridge.analysis.Crossroad;
import com.bioinfo.omicsbridge.analysis.Participant;
import com.bioinfo.omicsbridge.analysis.PathwayResult;
import com.bioinfo.omicsbridge.example.WarburgStudy;
import com.bioinfo.omicsbridge.model.AnalysisSettings;
import com.bioinfo.omicsbridge.model.Language;
import com.bioinfo.omicsbridge.report.ResultTableWriter.Table;
import com.bioinfo.omicsbridge.service.Analysis;
import com.bioinfo.omicsbridge.service.OmicsBridgeService;
import com.bioinfo.omicsbridge.service.Study;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

class ReportWritersTest {

    private static final Analysis WARBURG =
            new OmicsBridgeService().analyze(WarburgStudy.study(), AnalysisSettings.defaults());

    @Test
    void pathwayTableHasOneRowPerPathway() {
        String text = text(ResultTableWriter.Table.PATHWAYS);
        String[] lines = text.split("\n");
        assertTrue(lines[0].startsWith("pathway_id\tpathway\tcategory\t"));
        assertEquals(13, lines[0].split("\t").length);
        assertEquals(WARBURG.pathways().size() + 1, lines.length);
        assertTrue(text.contains("R-HSA-70171\tGlycolysis\tMetabolism\t"));
    }

    @Test
    void crossroadTableListsParticipantsWithTheirChange() {
        String text = text(ResultTableWriter.Table.CROSSROADS);
        String[] lines = text.split("\n");
        assertEquals(7, lines[0].split("\t").length);
        assertTrue(lines[1].startsWith("R-HSA-70510\tLDH tetramer oxidises LACT to PYR\t"));
        assertTrue(lines[1].contains("\tLDHA (+2.80)\t"));
        assertTrue(lines[1].endsWith("\tR-HSA-71849"));
    }

    @Test
    void tableNames() {
        assertEquals(ResultTableWriter.Table.CROSSROADS, Table.parse("Crossroads"));
        assertEquals(ResultTableWriter.Table.PATHWAYS, Table.parse(null));
        assertEquals(ResultTableWriter.Table.PATHWAYS, Table.parse("other"));
        assertEquals(
                "A (-1.50); B\tc (+0.25)",
                ResultTableWriter.participants(
                        List.of(
                                new Participant("A", "A", -1.5, 0),
                                new Participant("B", "B\tc", 0.25, 0))));
    }

    @Test
    void pdfIsReadableInBothLanguages() throws IOException {
        byte[] pdf = PdfReportWriter.write(WARBURG, Language.FR, "  Hypoxie  ");
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertTrue(document.getNumberOfPages() >= 2);
        }
        List<String> fr = PdfReportWriter.lines(WARBURG, Language.FR, "  Hypoxie  ");
        assertEquals("Hypoxie", fr.getFirst());
        assertTrue(fr.stream().anyMatch(l -> l.startsWith("Donnees simulees")));
        List<String> en = PdfReportWriter.lines(WARBURG, Language.EN, null);
        assertEquals("Omics-Bridge Linker", en.getFirst());
        assertTrue(en.stream().anyMatch(l -> l.startsWith("Thresholds: adjusted p <= 0.05")));
        assertTrue(en.stream().allMatch(l -> l.length() <= 105));
        assertTrue(PdfReportWriter.write(WARBURG, null, "").length > 0);
    }

    @Test
    void anEmptyAnalysisStillGivesAReport() {
        Analysis empty =
                new OmicsBridgeService().analyze(Study.empty(), AnalysisSettings.defaults());
        List<String> lines = PdfReportWriter.lines(empty, Language.EN, "");
        assertFalse(lines.stream().anyMatch(l -> l.startsWith("Simulated")));
        byte[] table = ResultTableWriter.write(empty, Table.PATHWAYS);
        assertEquals(1, new String(table, StandardCharsets.UTF_8).split("\n").length);
    }

    @Test
    void encodableRemovesAccentsAndUnknownCharacters() {
        assertEquals("Donnees ? a b", PdfReportWriter.encodable("Données → a\tb"));
        assertEquals("", PdfReportWriter.encodable(null));
        assertEquals("x y", PdfReportWriter.encodable("x\ny"));
        assertEquals("x y", PdfReportWriter.encodable("x\ry"));
    }

    @Test
    void aLongReportKeepsTheStrongestTwentyAndClipsWideLines() {
        List<PathwayResult> pathways = new ArrayList<>(WARBURG.pathways());
        pathways.add(
                0,
                new PathwayResult(
                        "R-HSA-1",
                        "N".repeat(120),
                        "Metabolism",
                        1,
                        1,
                        List.of("LDHA"),
                        List.of("lactate"),
                        1,
                        0,
                        0.01,
                        0.01,
                        0.01,
                        0.01));
        List<Crossroad> crossroads = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            crossroads.add(
                    new Crossroad(
                            "R-HSA-" + i,
                            "C".repeat(120),
                            List.of(new Participant("LDHA", "LDHA", 2, 0.01)),
                            List.of(new Participant("CHEBI:2", "lactate", 2, 0.01)),
                            Agreement.SAME,
                            4,
                            List.of()));
        }
        Analysis wide =
                new Analysis(
                        WARBURG.simulated(),
                        WARBURG.status(),
                        WARBURG.settings(),
                        WARBURG.genes(),
                        WARBURG.metabolites(),
                        WARBURG.differential(),
                        pathways,
                        crossroads,
                        WARBURG.network());
        List<String> lines = PdfReportWriter.lines(wide, Language.EN, "Run");
        assertTrue(lines.stream().anyMatch(l -> l.endsWith("...")));
        assertTrue(lines.stream().allMatch(l -> l.length() <= 105));
        assertEquals(20, lines.stream().filter(l -> l.startsWith("SAME")).count());
        assertTrue(PdfReportWriter.write(wide, Language.EN, "Run").length > 0);
    }

    private static String text(ResultTableWriter.Table table) {
        return new String(ResultTableWriter.write(WARBURG, table), StandardCharsets.UTF_8);
    }
}

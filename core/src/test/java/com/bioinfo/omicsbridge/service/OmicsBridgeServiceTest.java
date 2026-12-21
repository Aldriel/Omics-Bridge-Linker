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

package com.bioinfo.omicsbridge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bioinfo.omicsbridge.TinyReactome;
import com.bioinfo.omicsbridge.analysis.Crossroad;
import com.bioinfo.omicsbridge.analysis.PathwayResult;
import com.bioinfo.omicsbridge.model.AnalysisSettings;
import com.bioinfo.omicsbridge.model.Background;
import com.bioinfo.omicsbridge.model.Feature;
import com.bioinfo.omicsbridge.parse.ParseException;
import com.bioinfo.omicsbridge.reactome.Compound;
import com.bioinfo.omicsbridge.reactome.Pathway;
import com.bioinfo.omicsbridge.reactome.ReactomeData;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

class OmicsBridgeServiceTest {

    private static final OmicsBridgeService TINY = new OmicsBridgeService(TinyReactome.data());
    private static final AnalysisSettings DEFAULTS = AnalysisSettings.defaults();

    @Test
    void integratesBothTables() {
        Study study =
                new Study(
                        "genes.tsv",
                        "gene\tlog2FoldChange\tpadj\nLDHA\t2\t0.001\nHK2\t1.5\t0.01\n",
                        "met.csv",
                        "name,logFC,FDR\nlactate,2.4,0.001\nC00022,1.1,0.01\n",
                        false);
        Analysis analysis = TINY.analyze(study, DEFAULTS);
        assertEquals(AnalysisStatus.OK, analysis.status());
        assertFalse(analysis.simulated());
        assertEquals(DEFAULTS, analysis.settings());
        assertEquals(new LayerSummary("genes.tsv", 2, 2, 2, List.of(), 0), analysis.genes());
        assertEquals(new LayerSummary("met.csv", 2, 2, 2, List.of(), 0), analysis.metabolites());
        assertEquals("Glycolysis", analysis.pathways().getFirst().name());
        Crossroad ldh = analysis.crossroads().getFirst();
        assertEquals("R-HSA-10", ldh.reactionId());
        assertEquals(3, analysis.network().nodes().stream().filter(n -> n.row() == 0).count());
        assertEquals(
                List.of("lactate", "LDHA", "HK2", "pyruvate"),
                analysis.differential().stream().map(Feature::name).toList());
        assertEquals("HMDB", TINY.analyze(
                        new Study("", null, "", "HMDB0000190,3\n", false), DEFAULTS)
                .differential().getFirst().matchedBy());
    }

    @Test
    void duplicatesKeepTheStrongestRow() {
        Study study =
                Study.empty()
                        .withGenes(
                                "g",
                                "gene,logFC,FDR\nLDHA,1.2,0.04\nENSG00000134333,3,0.001\n"
                                        + "HK2,2,0.01\nHK2,-2.5,0.01\n");
        Analysis analysis = TINY.analyze(study, DEFAULTS);
        assertEquals(2, analysis.genes().mapped());
        Feature ldha = find(analysis, "LDHA");
        assertEquals(3, ldha.log2FoldChange());
        assertEquals("ENSEMBL", ldha.matchedBy());
        assertEquals(-2.5, find(analysis, "HK2").log2FoldChange());

        Study laterWeaker =
                Study.empty()
                        .withGenes(
                                "g",
                                "gene,logFC,FDR\nLDHA,3,0.001\nENSG00000134333,1.2,0.04\n"
                                        + "HK2,-2.5,0.01\nHK2,2,0.01\nPKM,-1.8,0.02\n"
                                        + "PKM,1.2,0.02\n");
        Analysis kept = TINY.analyze(laterWeaker, DEFAULTS);
        assertEquals(3, find(kept, "LDHA").log2FoldChange());
        assertEquals(-2.5, find(kept, "HK2").log2FoldChange());
        assertEquals(-1.8, find(kept, "PKM").log2FoldChange());
        assertTrue(analysis.crossroads().isEmpty(), "no metabolite table");
        assertEquals(LayerSummary.absent(), analysis.metabolites());
    }

    @Test
    void unknownIdentifiersAreListedOnce() {
        StringBuilder text = new StringBuilder("gene,logFC\n");
        for (int i = 0; i < 35; i++) {
            text.append("UNKNOWN").append(i).append(",2\n");
        }
        text.append("UNKNOWN0,2\n");
        Analysis analysis = TINY.analyze(Study.empty().withGenes("g", text.toString()), DEFAULTS);
        assertEquals(AnalysisStatus.NO_MAPPED, analysis.status());
        assertEquals(36, analysis.genes().unmappedCount());
        assertEquals(LayerSummary.MAX_UNMAPPED, analysis.genes().unmapped().size());
        assertEquals("UNKNOWN0", analysis.genes().unmapped().getFirst());
    }

    @Test
    void statusExplainsAnEmptyResult() {
        assertEquals(
                AnalysisStatus.NO_MAPPED, TINY.analyze(Study.empty(), DEFAULTS).status());
        assertEquals(
                AnalysisStatus.NO_DIFFERENTIAL,
                TINY.analyze(Study.empty().withGenes("g", "LDHA,0.2\n"), DEFAULTS).status());
        assertEquals(
                AnalysisStatus.NO_PATHWAY,
                TINY.analyze(Study.empty().withMetabolites("m", "ATP,2\n"), DEFAULTS).status());
    }

    @Test
    void settingsChangeWhatCounts() {
        Study study = Study.empty().withGenes("g", "gene,logFC,FDR\nLDHA,0.6,0.08\n");
        assertEquals(AnalysisStatus.NO_DIFFERENTIAL, TINY.analyze(study, DEFAULTS).status());
        AnalysisSettings loose = new AnalysisSettings(0.1, 0.5, Background.MEASURED, 150);
        Analysis analysis = TINY.analyze(study, loose);
        assertEquals(AnalysisStatus.OK, analysis.status());
        PathwayResult only = analysis.pathways().getFirst();
        assertEquals(1, only.geneSize(), "measured background holds LDHA alone");
        assertEquals(1, only.p(), 1e-12);
    }

    @Test
    void aMetaboliteWithoutCompoundIsShownByItsId() {
        ReactomeData data =
                ReactomeData.of(
                        List.of(new Pathway("R-1", "p", "c", Set.of(), Set.of("CHEBI:77"))),
                        List.of(),
                        List.<Compound>of(),
                        Map.of(),
                        Map.of("thing", "CHEBI:77"));
        Analysis analysis =
                new OmicsBridgeService(data)
                        .analyze(Study.empty().withMetabolites("m", "thing,2\n"), DEFAULTS);
        assertEquals("CHEBI:77", analysis.differential().getFirst().name());
        assertEquals(0, analysis.significantPathways(), "one feature out of one is no evidence");
    }

    @Test
    void unreadableTablesFail() {
        assertThrows(ParseException.class, () -> TINY.read(""));
        assertEquals(1, TINY.read("LDHA,1\n").size());
        Study bad = Study.empty().withMetabolites("m", "a,b\nc,d\n");
        assertThrows(ParseException.class, () -> TINY.analyze(bad, DEFAULTS));
    }

    @Test
    void studyHelpers() {
        Study empty = Study.empty();
        assertFalse(empty.hasTable());
        assertEquals("", new Study(null, null, null, null, false).genesFile());
        Study both = empty.withGenes("g", "x").withMetabolites("m", "y");
        assertTrue(both.hasTable());
        assertEquals("g", both.genesFile());
        assertEquals("y", both.metabolitesText());
        Study simulated = new Study("g", "x", "m", "y", true);
        assertFalse(simulated.withGenes("h", "z").simulated());
        assertTrue(Study.empty().withMetabolites("m", "y").hasTable());
        assertNull(empty.genesText());
    }

    private static Feature find(Analysis analysis, String id) {
        return analysis.differential().stream()
                .filter(f -> f.id().equals(id))
                .findFirst()
                .orElseThrow();
    }
}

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
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bioinfo.omicsbridge.analysis.Agreement;
import com.bioinfo.omicsbridge.analysis.Crossroad;
import com.bioinfo.omicsbridge.analysis.Participant;
import com.bioinfo.omicsbridge.analysis.PathwayResult;
import com.bioinfo.omicsbridge.example.WarburgStudy;
import com.bioinfo.omicsbridge.model.AnalysisSettings;
import com.bioinfo.omicsbridge.model.Background;

import org.junit.jupiter.api.Test;

import java.util.List;

/** End-to-end run of the simulated Warburg study on the shipped human Reactome. */
class WarburgPipelineTest {

    private static final OmicsBridgeService SERVICE = new OmicsBridgeService();
    private static final Analysis ANALYSIS =
            SERVICE.analyze(WarburgStudy.study(), AnalysisSettings.defaults());

    @Test
    void everyIdentifierFormatIsResolved() {
        assertTrue(ANALYSIS.simulated());
        assertEquals(AnalysisStatus.OK, ANALYSIS.status());
        assertEquals(WarburgStudy.GENES_FILE, ANALYSIS.genes().file());
        assertEquals(List.of("LOC105379", "novel_transcript_7"), ANALYSIS.genes().unmapped());
        assertEquals(List.of("Unknown m/z 245.0921"), ANALYSIS.metabolites().unmapped());
        assertTrue(ANALYSIS.genes().rows() > 500, "background genes");
        assertEquals(23, ANALYSIS.genes().differential());
        assertEquals(13, ANALYSIS.metabolites().differential());
        assertEquals(
                List.of("ENSEMBL", "NAME", "SYMBOL", "UNIPROT", "HMDB", "KEGG", "CHEBI"),
                List.of(
                        rule("LDHA"), rule("CHEBI:4167"), rule("SLC2A1"), rule("PKM"),
                        rule("CHEBI:422"), rule("CHEBI:15361"), rule("CHEBI:29806")));
    }

    @Test
    void glycolysisAndTheCitricAcidCycleLead() {
        List<String> top = ANALYSIS.pathways().stream().limit(3).map(PathwayResult::name).toList();
        assertTrue(top.contains("Glycolysis"), top.toString());
        assertTrue(top.contains("Citric acid cycle (TCA cycle)"), top.toString());
        PathwayResult glycolysis = pathway("Glycolysis");
        assertTrue(glycolysis.joint());
        assertTrue(glycolysis.q() < 1e-6);
        assertTrue(glycolysis.up() > glycolysis.down(), "glycolysis goes up");
        PathwayResult tca = pathway("Citric acid cycle (TCA cycle)");
        assertTrue(tca.down() > tca.up(), "the cycle goes down");
        assertTrue(ANALYSIS.significantPathways() >= 5);
    }

    @Test
    void lactateDehydrogenaseIsTheStrongestCrossroad() {
        Crossroad first = ANALYSIS.crossroads().getFirst();
        assertEquals("R-HSA-70510", first.reactionId());
        assertEquals(List.of("R-HSA-71849"), first.related(), "the reverse reaction");
        assertEquals(Agreement.SAME, first.agreement());
        assertEquals(
                List.of("LDHA"), first.genes().stream().map(Participant::name).toList());
        assertTrue(
                ANALYSIS.crossroads().stream()
                        .anyMatch(
                                c -> c.genes().stream().anyMatch(g -> g.id().equals("SDHB"))
                                        && c.metabolites().stream()
                                                .anyMatch(m -> m.name().equals("succinate"))));
        assertTrue(
                ANALYSIS.crossroads().stream()
                        .noneMatch(
                                c -> c.metabolites().stream()
                                        .anyMatch(m -> m.name().startsWith("ATP"))));
        assertTrue(ANALYSIS.network().nodes().size() > 20);
    }

    @Test
    void theMeasuredBackgroundIsStricter() {
        Analysis measured =
                SERVICE.analyze(
                        WarburgStudy.study(),
                        new AnalysisSettings(0.05, 1, Background.MEASURED, 150));
        PathwayResult glycolysis =
                measured.pathways().stream()
                        .filter(p -> p.name().equals("Glycolysis"))
                        .findFirst()
                        .orElseThrow();
        assertTrue(glycolysis.geneSize() < pathway("Glycolysis").geneSize());
        assertTrue(glycolysis.p() > pathway("Glycolysis").p());
    }

    @Test
    void theExampleIsReproducible() {
        assertEquals(WarburgStudy.genesText(), WarburgStudy.genesText());
        assertTrue(WarburgStudy.metabolitesText().startsWith("Compound,log2(FC),raw.pval,FDR\n"));
        assertTrue(WarburgStudy.genesText().split("\n").length > 400);
        assertTrue(WarburgStudy.genesText().contains("ZNF_FILTERED\t3.1\tNA"));
    }

    private static String rule(String id) {
        return ANALYSIS.differential().stream()
                .filter(f -> f.id().equals(id))
                .findFirst()
                .orElseThrow()
                .matchedBy();
    }

    private static PathwayResult pathway(String name) {
        return ANALYSIS.pathways().stream()
                .filter(p -> p.name().equals(name))
                .findFirst()
                .orElseThrow();
    }
}

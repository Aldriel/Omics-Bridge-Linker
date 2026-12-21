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

package com.bioinfo.omicsbridge.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bioinfo.omicsbridge.TinyReactome;
import com.bioinfo.omicsbridge.model.Background;
import com.bioinfo.omicsbridge.model.Feature;
import com.bioinfo.omicsbridge.model.Omics;
import com.bioinfo.omicsbridge.reactome.ReactomeData;
import com.bioinfo.omicsbridge.stats.BenjaminiHochberg;
import com.bioinfo.omicsbridge.stats.Hypergeometric;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

class AnalysisTest {

    private static final ReactomeData DATA = TinyReactome.data();

    private static final List<Feature> GENES =
            List.of(
                    gene("LDHA", 2, true),
                    gene("HK2", 1.5, true),
                    gene("SDHB", -1.2, true),
                    gene("EGFR", 0.1, false));

    private static final List<Feature> METABOLITES =
            List.of(
                    metabolite("CHEBI:2", "lactate", 2.4, true),
                    metabolite("CHEBI:1", "glucose", -1.5, true),
                    metabolite("CHEBI:4", "succinate", 0.2, false));

    @Test
    void jointEnrichmentAgainstReactome() {
        List<PathwayResult> results =
                new EnrichmentAnalyzer(DATA).analyze(GENES, METABOLITES, Background.REACTOME);
        assertEquals(2, results.size(), "the signalling pathway has no hit");
        PathwayResult glycolysis = results.get(0);
        assertEquals("Glycolysis", glycolysis.name());
        assertEquals("Metabolism", glycolysis.category());
        assertEquals(List.of("HK2", "LDHA"), glycolysis.geneHits());
        assertEquals(List.of("glucose", "lactate"), glycolysis.metaboliteHits());
        assertEquals(3, glycolysis.geneSize());
        assertEquals(3, glycolysis.metaboliteSize());
        assertEquals(3, glycolysis.up());
        assertEquals(1, glycolysis.down());
        assertEquals(Hypergeometric.upperTail(2, 7, 3, 3), glycolysis.geneP(), 1e-15);
        assertEquals(Hypergeometric.upperTail(2, 5, 3, 2), glycolysis.metaboliteP(), 1e-15);
        assertEquals(Hypergeometric.upperTail(4, 12, 6, 5), glycolysis.p(), 1e-15);
        assertTrue(glycolysis.joint());

        PathwayResult tca = results.get(1);
        assertEquals(Hypergeometric.upperTail(1, 12, 4, 5), tca.p(), 1e-15);
        assertEquals(1, tca.metaboliteP());
        assertFalse(tca.joint());
        PathwayResult metabolitesOnly =
                new PathwayResult(
                        "R-HSA-2",
                        "TCA cycle",
                        "Metabolism",
                        2,
                        2,
                        List.of(),
                        List.of("succinate"),
                        1,
                        0,
                        1,
                        0.2,
                        0.2,
                        0.4);
        assertFalse(metabolitesOnly.joint());

        double[] q =
                BenjaminiHochberg.adjust(
                        new double[] {glycolysis.p(), tca.p(), 1});
        assertEquals(q[0], glycolysis.q(), 1e-15);
        assertEquals(q[1], tca.q(), 1e-15);
    }

    @Test
    void measuredBackgroundOnlyCountsWhatTheAssaySaw() {
        List<Feature> genes = new java.util.ArrayList<>(GENES);
        genes.add(gene("NOT_IN_REACTOME", 5, true));
        List<PathwayResult> results =
                new EnrichmentAnalyzer(DATA).analyze(genes, METABOLITES, Background.MEASURED);
        PathwayResult glycolysis = results.get(0);
        assertEquals(2, glycolysis.geneSize(), "PKM was not measured");
        assertEquals(2, glycolysis.metaboliteSize(), "pyruvate was not measured");
        assertEquals(Hypergeometric.upperTail(4, 7, 4, 5), glycolysis.p(), 1e-15);
    }

    @Test
    void crossroadsMergeIdenticalReactionsAndLeaveHubsOut() {
        List<Feature> metabolites =
                List.of(
                        metabolite("CHEBI:2", "lactate", 2.4, true),
                        metabolite("CHEBI:3", "pyruvate", 1.1, true),
                        metabolite("CHEBI:1", "glucose", -1.5, true),
                        metabolite("CHEBI:9", "ATP", 1.0, true));
        List<Crossroad> found = new CrossroadFinder(DATA).find(GENES, metabolites, 150);
        assertEquals(2, found.size());
        Crossroad ldh = found.get(0);
        assertEquals("R-HSA-10", ldh.reactionId());
        assertEquals(List.of("R-HSA-11"), ldh.related());
        assertEquals(Agreement.SAME, ldh.agreement());
        assertEquals(2 + 2.4 + 1.1, ldh.score(), 1e-12);
        assertEquals(List.of("lactate", "pyruvate"), names(ldh.metabolites()));
        Crossroad hexokinase = found.get(1);
        assertEquals(Agreement.OPPOSITE, hexokinase.agreement());
        assertEquals(List.of("glucose"), names(hexokinase.metabolites()));

        List<Crossroad> withHubs = new CrossroadFinder(DATA).find(GENES, metabolites, 1000);
        assertEquals(
                List.of("ATP", "glucose"),
                names(withHubs.stream().filter(c -> c.reactionId().equals("R-HSA-12"))
                        .findFirst().orElseThrow().metabolites()));
    }

    @Test
    void noCrossroadWithoutBothLayers() {
        assertTrue(new CrossroadFinder(DATA).find(GENES, List.of(), 150).isEmpty());
        assertTrue(new CrossroadFinder(DATA).find(List.of(), METABOLITES, 150).isEmpty());
        assertTrue(
                new CrossroadFinder(DATA)
                        .find(List.of(gene("EGFR", 3, true)), METABOLITES, 150)
                        .isEmpty());
    }

    @Test
    void agreementClassifiesSigns() {
        Participant up = new Participant("A", "A", 1, 0.01);
        Participant down = new Participant("B", "B", -1, 0.01);
        assertEquals(Agreement.SAME, Agreement.of(List.of(up), List.of(up)));
        assertEquals(Agreement.SAME, Agreement.of(List.of(down), List.of(down)));
        assertEquals(Agreement.OPPOSITE, Agreement.of(List.of(up), List.of(down)));
        assertEquals(Agreement.MIXED, Agreement.of(List.of(up, down), List.of(up)));
        assertEquals(Agreement.MIXED, Agreement.of(List.of(up), List.of(up, down)));
    }

    @Test
    void networkPlacesEachNodeOnceInItsColumn() {
        List<Feature> metabolites =
                List.of(
                        metabolite("CHEBI:2", "lactate", 2.4, true),
                        metabolite("CHEBI:3", "pyruvate", 1.1, true),
                        metabolite("CHEBI:1", "glucose", -1.5, true),
                        metabolite("CHEBI:4", "succinate", 1.9, true));
        List<Crossroad> found = new CrossroadFinder(DATA).find(GENES, metabolites, 150);
        Network network = NetworkBuilder.build(found, 24);
        assertEquals(3, count(network, Network.Kind.REACTION));
        assertEquals(4, count(network, Network.Kind.METABOLITE));
        assertEquals(3, count(network, Network.Kind.GENE));
        assertEquals(4, network.height());
        assertEquals(2 + 1 + 1 + 1 + 1 + 1, network.edges().size());
        for (Network.Kind kind : Network.Kind.values()) {
            Set<Integer> rows = new HashSet<>();
            network.nodes().stream()
                    .filter(n -> n.kind() == kind)
                    .forEach(n -> assertTrue(rows.add(n.row()), "rows are unique"));
        }
        Network.Node lactate =
                network.nodes().stream()
                        .filter(n -> n.id().equals("CHEBI:2"))
                        .findFirst()
                        .orElseThrow();
        assertEquals(2.4, lactate.log2FoldChange());

        assertEquals(1, count(NetworkBuilder.build(found, 1), Network.Kind.REACTION));
        Network empty = NetworkBuilder.build(List.of(), 24);
        assertTrue(empty.nodes().isEmpty());
        assertEquals(0, empty.height());

        Crossroad bare =
                new Crossroad(
                        "R-HSA-99",
                        "alone",
                        List.of(),
                        List.of(),
                        Agreement.SAME,
                        0,
                        List.of());
        Network isolated = NetworkBuilder.build(List.of(bare), 24);
        assertEquals(1, isolated.nodes().size());
        assertEquals(0, isolated.nodes().getFirst().row());

        Crossroad sameId =
                new Crossroad(
                        "CHEBI:2",
                        "named like a metabolite",
                        List.of(new Participant("LDHA", "LDHA", 2, 0.01)),
                        List.of(
                                new Participant("CHEBI:2", "lactate", 2.4, 0.01),
                                new Participant("CHEBI:3", "pyruvate", 1.1, 0.01)),
                        Agreement.SAME,
                        5,
                        List.of());
        Network shared = NetworkBuilder.build(List.of(sameId), 24);
        assertEquals(4, shared.nodes().size());
        assertEquals(3, shared.edges().size());
    }

    @Test
    void participantComesFromAFeature() {
        assertEquals(
                new Participant("LDHA", "LDHA", 2, 0.001),
                Participant.of(gene("LDHA", 2, true)));
    }

    private static long count(Network network, Network.Kind kind) {
        return network.nodes().stream().filter(n -> n.kind() == kind).count();
    }

    private static List<String> names(List<Participant> participants) {
        return participants.stream().map(Participant::name).toList();
    }

    private static Feature gene(String symbol, double fold, boolean differential) {
        return new Feature(Omics.GENE, symbol, symbol, symbol, "SYMBOL", fold, 0.001, differential);
    }

    private static Feature metabolite(String id, String name, double fold, boolean differential) {
        return new Feature(Omics.METABOLITE, name, id, name, "NAME", fold, 0.001, differential);
    }
}

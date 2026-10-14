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

package com.bioinfo.omicsbridge;

import com.bioinfo.omicsbridge.reactome.Compound;
import com.bioinfo.omicsbridge.reactome.Pathway;
import com.bioinfo.omicsbridge.reactome.Reaction;
import com.bioinfo.omicsbridge.reactome.ReactomeData;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A hand-made Reactome small enough to compute the expected numbers by hand.
 *
 * <p>Glycolysis: genes HK2, LDHA, PKM; metabolites glucose (1), lactate (2), pyruvate (3).
 * TCA: genes SDHB, FH; metabolites succinate (4), fumarate (5). Signalling: genes EGFR, KRAS,
 * no metabolite. ATP (9) is a hub in 500 reactions.
 */
public final class TinyReactome {

    private TinyReactome() {}

    /** The data. */
    public static ReactomeData data() {
        return ReactomeData.of(
                List.of(
                        new Pathway(
                                "R-HSA-1",
                                "Glycolysis",
                                "Metabolism",
                                Set.of("HK2", "LDHA", "PKM"),
                                Set.of("CHEBI:1", "CHEBI:2", "CHEBI:3")),
                        new Pathway(
                                "R-HSA-2",
                                "TCA cycle",
                                "Metabolism",
                                Set.of("SDHB", "FH"),
                                Set.of("CHEBI:4", "CHEBI:5")),
                        new Pathway(
                                "R-HSA-3",
                                "Signalling",
                                "Signal Transduction",
                                Set.of("EGFR", "KRAS"),
                                Set.of())),
                List.of(
                        new Reaction(
                                "R-HSA-10",
                                "LDH reduces pyruvate",
                                Set.of("LDHA"),
                                Set.of("CHEBI:2", "CHEBI:3")),
                        new Reaction(
                                "R-HSA-11",
                                "LDH oxidises lactate",
                                Set.of("LDHA"),
                                Set.of("CHEBI:2", "CHEBI:3")),
                        new Reaction(
                                "R-HSA-12",
                                "Hexokinase",
                                Set.of("HK2"),
                                Set.of("CHEBI:1", "CHEBI:9")),
                        new Reaction(
                                "R-HSA-13",
                                "SDH",
                                Set.of("SDHB"),
                                Set.of("CHEBI:4", "CHEBI:5"))),
                List.of(
                        new Compound("CHEBI:1", "glucose", 60),
                        new Compound("CHEBI:2", "lactate", 19),
                        new Compound("CHEBI:3", "pyruvate", 43),
                        new Compound("CHEBI:4", "succinate", 70),
                        new Compound("CHEBI:5", "fumarate", 9),
                        new Compound("CHEBI:9", "ATP", 500)),
                Map.of(
                        "HK2", "HK2",
                        "LDHA", "LDHA",
                        "ENSG00000134333", "LDHA",
                        "P14618", "PKM",
                        "PKM", "PKM",
                        "SDHB", "SDHB",
                        "FH", "FH",
                        "EGFR", "EGFR",
                        "KRAS", "KRAS",
                        "GLUT1", "HK2"),
                Map.of(
                        "CHEBI:1", "CHEBI:1",
                        "glucose", "CHEBI:1",
                        "HMDB0000190", "CHEBI:2",
                        "lactate", "CHEBI:2",
                        "C00022", "CHEBI:3",
                        "succinate", "CHEBI:4",
                        "fumarate", "CHEBI:5",
                        "atp", "CHEBI:9"));
    }
}

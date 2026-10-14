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

package com.bioinfo.omicsbridge.reactome;

import java.util.Set;

/**
 * A Reactome reaction in which at least one protein and one small molecule take part, as input,
 * output, catalyst or regulator.
 *
 * @param id stable identifier, R-HSA-…
 * @param name reaction name
 * @param genes HGNC symbols of the participating proteins
 * @param metabolites ChEBI identifiers of the participating small molecules
 */
public record Reaction(String id, String name, Set<String> genes, Set<String> metabolites) {

    /** Copies the sets so the record stays immutable. */
    public Reaction {
        genes = Set.copyOf(genes);
        metabolites = Set.copyOf(metabolites);
    }
}

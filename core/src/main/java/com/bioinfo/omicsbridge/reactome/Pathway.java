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
 * A lowest-level Reactome pathway, such as "Glycolysis".
 *
 * @param id stable identifier, R-HSA-…
 * @param name pathway name
 * @param category top-level ancestor, such as "Metabolism"
 * @param genes HGNC symbols of its proteins
 * @param metabolites ChEBI identifiers ({@code CHEBI:n}) of its small molecules
 */
public record Pathway(
        String id, String name, String category, Set<String> genes, Set<String> metabolites) {

    /** Copies the sets so the record stays immutable. */
    public Pathway {
        genes = Set.copyOf(genes);
        metabolites = Set.copyOf(metabolites);
    }
}

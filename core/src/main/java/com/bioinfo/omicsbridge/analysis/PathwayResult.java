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

import java.util.List;

/**
 * Enrichment of one pathway.
 *
 * @param id Reactome identifier
 * @param name pathway name
 * @param category top-level ancestor
 * @param geneSize genes of the pathway in the background
 * @param metaboliteSize metabolites of the pathway in the background
 * @param geneHits differential genes of the pathway, by symbol
 * @param metaboliteHits differential metabolites of the pathway, by name
 * @param up differential features going up
 * @param down differential features going down
 * @param geneP hypergeometric p-value of the genes alone
 * @param metaboliteP hypergeometric p-value of the metabolites alone
 * @param p joint p-value, genes and metabolites pooled in one background
 * @param q Benjamini-Hochberg adjustment of the joint p-value over every tested pathway
 */
public record PathwayResult(
        String id,
        String name,
        String category,
        int geneSize,
        int metaboliteSize,
        List<String> geneHits,
        List<String> metaboliteHits,
        int up,
        int down,
        double geneP,
        double metaboliteP,
        double p,
        double q) {

    /** Copies the lists so the record stays immutable. */
    public PathwayResult {
        geneHits = List.copyOf(geneHits);
        metaboliteHits = List.copyOf(metaboliteHits);
    }

    /** Whether both layers contribute: a pathway seen by the genes and by the metabolites. */
    public boolean joint() {
        return !geneHits.isEmpty() && !metaboliteHits.isEmpty();
    }
}

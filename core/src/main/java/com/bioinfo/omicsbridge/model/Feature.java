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

package com.bioinfo.omicsbridge.model;

/**
 * A measurement resolved to its Reactome identity.
 *
 * @param omics gene or metabolite
 * @param input identifier as typed in the table
 * @param id HGNC symbol for a gene, {@code CHEBI:n} for a metabolite
 * @param name display name: the symbol, or the ChEBI name
 * @param matchedBy rule that recognised the identifier (SYMBOL, ENSEMBL, HMDB, NAME…)
 * @param log2FoldChange log2 fold change
 * @param adjustedP adjusted p-value
 * @param differential whether it passes the thresholds
 */
public record Feature(
        Omics omics,
        String input,
        String id,
        String name,
        String matchedBy,
        double log2FoldChange,
        double adjustedP,
        boolean differential) {

    /** Sign of the fold change. */
    public Direction direction() {
        return Direction.of(log2FoldChange);
    }
}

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
 * How the fold changes of a crossroad line up. Reactome lists participants without saying which
 * is substrate and which is product in this export, so the agreement describes the data; it does
 * not claim a flux direction.
 */
public enum Agreement {
    /** Every gene and every metabolite moves the same way: a coordinated shift. */
    SAME,
    /** The genes move one way and the metabolites the other, such as an enzyme up and its
     * substrate depleted. */
    OPPOSITE,
    /** Signs differ within the genes or within the metabolites. */
    MIXED;

    /**
     * Classifies the fold changes of a crossroad.
     *
     * @param genes differential genes, at least one
     * @param metabolites differential metabolites, at least one
     * @return the agreement
     */
    public static Agreement of(List<Participant> genes, List<Participant> metabolites) {
        int geneSign = sign(genes);
        int metaboliteSign = sign(metabolites);
        if (geneSign == 0 || metaboliteSign == 0) {
            return MIXED;
        }
        return geneSign == metaboliteSign ? SAME : OPPOSITE;
    }

    /** +1 when all go up, -1 when all go down, 0 otherwise. */
    private static int sign(List<Participant> participants) {
        boolean up = participants.stream().allMatch(p -> p.log2FoldChange() > 0);
        boolean down = participants.stream().allMatch(p -> p.log2FoldChange() < 0);
        if (up) {
            return 1;
        }
        return down ? -1 : 0;
    }
}

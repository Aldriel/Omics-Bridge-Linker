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

import com.bioinfo.omicsbridge.model.Feature;

/**
 * A differential gene or metabolite taking part in a crossroad.
 *
 * @param id HGNC symbol or {@code CHEBI:n}
 * @param name symbol or ChEBI name
 * @param log2FoldChange log2 fold change
 * @param adjustedP adjusted p-value
 */
public record Participant(String id, String name, double log2FoldChange, double adjustedP) {

    /** Participant built from a resolved feature. */
    public static Participant of(Feature feature) {
        return new Participant(
                feature.id(), feature.name(), feature.log2FoldChange(), feature.adjustedP());
    }
}

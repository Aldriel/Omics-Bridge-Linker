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

import java.util.List;

/**
 * What became of one table.
 *
 * @param file file name, blank when the table is absent
 * @param rows data rows read
 * @param mapped distinct identities recognised in Reactome
 * @param differential recognised identities passing the thresholds
 * @param unmapped identifiers nobody recognised, at most {@link #MAX_UNMAPPED}
 * @param unmappedCount number of unrecognised rows
 */
public record LayerSummary(
        String file, int rows, int mapped, int differential, List<String> unmapped,
        int unmappedCount) {

    /** Unrecognised identifiers listed in the summary. */
    public static final int MAX_UNMAPPED = 30;

    /** Copies the list so the record stays immutable. */
    public LayerSummary {
        unmapped = List.copyOf(unmapped);
    }

    /** Summary of an absent table. */
    public static LayerSummary absent() {
        return new LayerSummary("", 0, 0, 0, List.of(), 0);
    }
}

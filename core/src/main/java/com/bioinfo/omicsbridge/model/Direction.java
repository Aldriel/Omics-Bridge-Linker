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

/** Sign of a log2 fold change. */
public enum Direction {
    UP,
    DOWN,
    UNCHANGED;

    /**
     * Direction of a fold change.
     *
     * @param log2FoldChange log2 of treated over control
     * @return UP above zero, DOWN below, UNCHANGED at zero
     */
    public static Direction of(double log2FoldChange) {
        if (log2FoldChange > 0) {
            return UP;
        }
        if (log2FoldChange < 0) {
            return DOWN;
        }
        return UNCHANGED;
    }
}

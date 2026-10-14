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
 * Thresholds chosen by the visitor. The constructor refuses values outside the documented ranges
 * and puts the stable error code in the exception message.
 *
 * @param maxAdjustedP a feature is differential when its adjusted p-value is at most this, in
 *     (0, 1]
 * @param minAbsLog2FoldChange and its absolute log2 fold change is at least this, in [0, 20]
 * @param background population of the enrichment test
 * @param hubLimit metabolites taking part in more reactions than this (water, ATP, H+) are left
 *     out of the crossroads, in [1, 100000]
 */
public record AnalysisSettings(
        double maxAdjustedP, double minAbsLog2FoldChange, Background background, int hubLimit) {

    /** Default adjusted p-value cut-off. */
    public static final double DEFAULT_P = 0.05;

    /** Default absolute log2 fold change cut-off, a doubling. */
    public static final double DEFAULT_FOLD = 1.0;

    /** Default hub limit; ATP, water, NAD+ and CO2 are all above it, lactate is far below. */
    public static final int DEFAULT_HUB_LIMIT = 150;

    /** Checks the ranges. */
    public AnalysisSettings {
        if (!(maxAdjustedP > 0 && maxAdjustedP <= 1)) {
            throw new IllegalArgumentException("P_VALUE");
        }
        if (!(minAbsLog2FoldChange >= 0 && minAbsLog2FoldChange <= 20)) {
            throw new IllegalArgumentException("FOLD_CHANGE");
        }
        if (hubLimit < 1 || hubLimit > 100_000) {
            throw new IllegalArgumentException("HUB_LIMIT");
        }
        background = background == null ? Background.REACTOME : background;
    }

    /** The defaults: adjusted p at most 0.05, at least a doubling, Reactome background. */
    public static AnalysisSettings defaults() {
        return new AnalysisSettings(
                DEFAULT_P, DEFAULT_FOLD, Background.REACTOME, DEFAULT_HUB_LIMIT);
    }

    /**
     * Whether a measurement passes both thresholds.
     *
     * @param log2FoldChange log2 fold change
     * @param adjustedP adjusted p-value
     * @return true for a differential feature
     */
    public boolean differential(double log2FoldChange, double adjustedP) {
        return adjustedP <= maxAdjustedP && Math.abs(log2FoldChange) >= minAbsLog2FoldChange;
    }
}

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

import com.bioinfo.omicsbridge.analysis.Crossroad;
import com.bioinfo.omicsbridge.analysis.Network;
import com.bioinfo.omicsbridge.analysis.PathwayResult;
import com.bioinfo.omicsbridge.model.AnalysisSettings;
import com.bioinfo.omicsbridge.model.Feature;

import java.util.List;

/**
 * Result of one integration.
 *
 * @param simulated true for the built-in demonstration
 * @param status outcome
 * @param settings thresholds used
 * @param genes what became of the gene table
 * @param metabolites what became of the metabolite table
 * @param differential differential features of both layers, strongest change first
 * @param pathways enriched pathways, most significant first
 * @param crossroads gene-metabolite crossroads, strongest first
 * @param network the strongest crossroads, laid out in three columns
 */
public record Analysis(
        boolean simulated,
        AnalysisStatus status,
        AnalysisSettings settings,
        LayerSummary genes,
        LayerSummary metabolites,
        List<Feature> differential,
        List<PathwayResult> pathways,
        List<Crossroad> crossroads,
        Network network) {

    /** Copies the lists so the record stays immutable. */
    public Analysis {
        differential = List.copyOf(differential);
        pathways = List.copyOf(pathways);
        crossroads = List.copyOf(crossroads);
    }

    /** Pathways whose adjusted p-value is at most 0.05. */
    public long significantPathways() {
        return pathways.stream().filter(p -> p.q() <= 0.05).count();
    }
}

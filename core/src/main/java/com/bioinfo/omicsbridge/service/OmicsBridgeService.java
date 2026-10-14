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
import com.bioinfo.omicsbridge.analysis.CrossroadFinder;
import com.bioinfo.omicsbridge.analysis.EnrichmentAnalyzer;
import com.bioinfo.omicsbridge.analysis.NetworkBuilder;
import com.bioinfo.omicsbridge.analysis.PathwayResult;
import com.bioinfo.omicsbridge.model.AnalysisSettings;
import com.bioinfo.omicsbridge.model.Feature;
import com.bioinfo.omicsbridge.model.Measurement;
import com.bioinfo.omicsbridge.model.Omics;
import com.bioinfo.omicsbridge.parse.TableReader;
import com.bioinfo.omicsbridge.reactome.Compound;
import com.bioinfo.omicsbridge.reactome.ReactomeData;
import com.bioinfo.omicsbridge.resolve.ResolverChain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Facade of the integration. It reads both tables, resolves the identifiers, tests the pathways,
 * finds the crossroads and lays out the network. The desktop model and the REST server only talk
 * to this class.
 */
public final class OmicsBridgeService {

    private final ReactomeData data;
    private final ResolverChain geneResolver;
    private final ResolverChain metaboliteResolver;
    private final EnrichmentAnalyzer enrichment;
    private final CrossroadFinder crossroads;

    /** Service over the shipped human Reactome. */
    public OmicsBridgeService() {
        this(ReactomeData.shipped());
    }

    /**
     * Service over explicit data, so tests can use a small Reactome.
     *
     * @param data Reactome data
     */
    public OmicsBridgeService(ReactomeData data) {
        this.data = data;
        this.geneResolver = ResolverChain.genes(data);
        this.metaboliteResolver = ResolverChain.metabolites(data);
        this.enrichment = new EnrichmentAnalyzer(data);
        this.crossroads = new CrossroadFinder(data);
    }

    /**
     * Checks that a table can be read, so an interface can refuse it at once.
     *
     * @param text table text
     * @return the rows
     * @throws com.bioinfo.omicsbridge.parse.ParseException when it cannot be read
     */
    public List<Measurement> read(String text) {
        return TableReader.read(text);
    }

    /**
     * Integrates a study.
     *
     * @param study the tables
     * @param settings thresholds
     * @return the result
     * @throws com.bioinfo.omicsbridge.parse.ParseException when a table cannot be read
     */
    public Analysis analyze(Study study, AnalysisSettings settings) {
        List<String> unmappedGenes = new ArrayList<>();
        List<String> unmappedMetabolites = new ArrayList<>();
        List<Measurement> geneTable =
                study.genesText() == null ? List.of() : TableReader.read(study.genesText());
        List<Measurement> metaboliteTable =
                study.metabolitesText() == null
                        ? List.of()
                        : TableReader.read(study.metabolitesText());
        List<Feature> genes = resolve(Omics.GENE, geneTable, settings, unmappedGenes);
        List<Feature> metabolites =
                resolve(Omics.METABOLITE, metaboliteTable, settings, unmappedMetabolites);

        List<PathwayResult> pathways =
                enrichment.analyze(genes, metabolites, settings.background());
        List<Crossroad> found = crossroads.find(genes, metabolites, settings.hubLimit());
        List<Feature> differential = new ArrayList<>();
        genes.stream().filter(Feature::differential).forEach(differential::add);
        metabolites.stream().filter(Feature::differential).forEach(differential::add);
        differential.sort(
                Comparator.comparingDouble((Feature f) -> -Math.abs(f.log2FoldChange()))
                        .thenComparing(Feature::id));

        return new Analysis(
                study.simulated(),
                status(genes, metabolites, differential, pathways),
                settings,
                summary(
                        study.genesFile(),
                        study.genesText(),
                        geneTable.size(),
                        genes,
                        unmappedGenes),
                summary(
                        study.metabolitesFile(),
                        study.metabolitesText(),
                        metaboliteTable.size(),
                        metabolites,
                        unmappedMetabolites),
                differential,
                pathways,
                found,
                NetworkBuilder.build(found, NetworkBuilder.DEFAULT_LIMIT));
    }

    /**
     * Resolves the rows of one table. A feature listed twice (a symbol and its alias) keeps the
     * row with the smallest adjusted p-value, then the largest change.
     */
    private List<Feature> resolve(
            Omics omics,
            List<Measurement> rows,
            AnalysisSettings settings,
            List<String> unmapped) {
        ResolverChain chain = omics == Omics.GENE ? geneResolver : metaboliteResolver;
        Map<String, Feature> byId = new LinkedHashMap<>();
        for (Measurement row : rows) {
            ResolverChain.Resolved resolved = chain.resolve(row.identifier());
            if (resolved == null) {
                unmapped.add(row.identifier());
                continue;
            }
            Feature feature =
                    new Feature(
                            omics,
                            row.identifier(),
                            resolved.id(),
                            displayName(omics, resolved.id()),
                            resolved.rule(),
                            row.log2FoldChange(),
                            row.adjustedP(),
                            settings.differential(row.log2FoldChange(), row.adjustedP()));
            byId.merge(feature.id(), feature, OmicsBridgeService::stronger);
        }
        return new ArrayList<>(byId.values());
    }

    private static Feature stronger(Feature a, Feature b) {
        if (a.adjustedP() != b.adjustedP()) {
            return a.adjustedP() < b.adjustedP() ? a : b;
        }
        return Math.abs(a.log2FoldChange()) >= Math.abs(b.log2FoldChange()) ? a : b;
    }

    private String displayName(Omics omics, String id) {
        if (omics == Omics.GENE) {
            return id;
        }
        Compound compound = data.compound(id);
        return compound == null ? id : compound.name();
    }

    private static AnalysisStatus status(
            List<Feature> genes,
            List<Feature> metabolites,
            List<Feature> differential,
            List<PathwayResult> pathways) {
        if (genes.isEmpty() && metabolites.isEmpty()) {
            return AnalysisStatus.NO_MAPPED;
        }
        if (differential.isEmpty()) {
            return AnalysisStatus.NO_DIFFERENTIAL;
        }
        return pathways.isEmpty() ? AnalysisStatus.NO_PATHWAY : AnalysisStatus.OK;
    }

    private static LayerSummary summary(
            String file, String text, int rows, List<Feature> features, List<String> unmapped) {
        if (text == null) {
            return LayerSummary.absent();
        }
        Set<String> distinct = new LinkedHashSet<>(unmapped);
        List<String> shown = distinct.stream().limit(LayerSummary.MAX_UNMAPPED).toList();
        int differential = (int) features.stream().filter(Feature::differential).count();
        return new LayerSummary(file, rows, features.size(), differential, shown, unmapped.size());
    }
}

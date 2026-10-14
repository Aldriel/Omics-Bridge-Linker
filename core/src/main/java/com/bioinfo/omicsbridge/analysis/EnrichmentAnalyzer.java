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

import com.bioinfo.omicsbridge.model.Background;
import com.bioinfo.omicsbridge.model.Feature;
import com.bioinfo.omicsbridge.reactome.Pathway;
import com.bioinfo.omicsbridge.reactome.ReactomeData;
import com.bioinfo.omicsbridge.stats.BenjaminiHochberg;
import com.bioinfo.omicsbridge.stats.Hypergeometric;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Joint over-representation analysis of genes and metabolites.
 *
 * <p>Genes and metabolites are pooled into one background: a pathway of 30 genes and 29
 * metabolites is a set of 59 features, and the hypergeometric test asks whether the differential
 * features of both layers fall in it more often than chance. The p-values of each layer alone
 * are reported too, so a pathway carried by a single layer is visible. Every pathway with at
 * least one feature in the background is tested, and the Benjamini-Hochberg correction runs over
 * that whole family.
 */
public final class EnrichmentAnalyzer {

    private final ReactomeData data;

    /**
     * Creates the analyzer.
     *
     * @param data Reactome pathways
     */
    public EnrichmentAnalyzer(ReactomeData data) {
        this.data = data;
    }

    /**
     * Tests every pathway.
     *
     * @param genes resolved genes, differential or not
     * @param metabolites resolved metabolites, differential or not
     * @param background population of the test
     * @return pathways with at least one differential feature, most significant first
     */
    public List<PathwayResult> analyze(
            List<Feature> genes, List<Feature> metabolites, Background background) {
        Set<String> geneUniverse = universe(genes, background, true);
        Set<String> metaboliteUniverse = universe(metabolites, background, false);
        Map<String, Feature> geneHits = hits(genes, geneUniverse);
        Map<String, Feature> metaboliteHits = hits(metabolites, metaboliteUniverse);

        List<PathwayResult> tested = new ArrayList<>();
        for (Pathway pathway : data.pathways()) {
            Layer g = layer(pathway.genes(), geneUniverse, geneHits);
            Layer m = layer(pathway.metabolites(), metaboliteUniverse, metaboliteHits);
            if (g.size() + m.size() == 0) {
                continue;
            }
            double geneP =
                    Hypergeometric.upperTail(
                            g.hits().size(), geneUniverse.size(), g.size(), geneHits.size());
            double metaboliteP =
                    Hypergeometric.upperTail(
                            m.hits().size(),
                            metaboliteUniverse.size(),
                            m.size(),
                            metaboliteHits.size());
            double p =
                    Hypergeometric.upperTail(
                            g.hits().size() + m.hits().size(),
                            geneUniverse.size() + metaboliteUniverse.size(),
                            g.size() + m.size(),
                            geneHits.size() + metaboliteHits.size());
            int up = 0;
            for (Feature hit : concat(g.hits(), m.hits())) {
                if (hit.log2FoldChange() > 0) {
                    up++;
                }
            }
            int total = g.hits().size() + m.hits().size();
            tested.add(
                    new PathwayResult(
                            pathway.id(),
                            pathway.name(),
                            pathway.category(),
                            g.size(),
                            m.size(),
                            names(g.hits()),
                            names(m.hits()),
                            up,
                            total - up,
                            geneP,
                            metaboliteP,
                            p,
                            1));
        }
        return adjusted(tested);
    }

    /** Features of one layer of a pathway inside the background, and the differential ones. */
    private record Layer(int size, List<Feature> hits) {}

    private static Layer layer(
            Set<String> members, Set<String> universe, Map<String, Feature> hits) {
        int size = 0;
        List<Feature> found = new ArrayList<>();
        for (String member : members) {
            if (universe.contains(member)) {
                size++;
                Feature hit = hits.get(member);
                if (hit != null) {
                    found.add(hit);
                }
            }
        }
        return new Layer(size, found);
    }

    private Set<String> universe(List<Feature> features, Background background, boolean genes) {
        Set<String> annotated = new HashSet<>();
        for (Pathway pathway : data.pathways()) {
            annotated.addAll(genes ? pathway.genes() : pathway.metabolites());
        }
        if (background == Background.REACTOME) {
            return annotated;
        }
        Set<String> measured = new HashSet<>();
        for (Feature feature : features) {
            if (annotated.contains(feature.id())) {
                measured.add(feature.id());
            }
        }
        return measured;
    }

    private static Map<String, Feature> hits(List<Feature> features, Set<String> universe) {
        Map<String, Feature> hits = new HashMap<>();
        for (Feature feature : features) {
            if (feature.differential() && universe.contains(feature.id())) {
                hits.put(feature.id(), feature);
            }
        }
        return hits;
    }

    /** Fills q, keeps the pathways with a hit, and sorts them. */
    private static List<PathwayResult> adjusted(List<PathwayResult> tested) {
        double[] p = new double[tested.size()];
        for (int i = 0; i < p.length; i++) {
            p[i] = tested.get(i).p();
        }
        double[] q = BenjaminiHochberg.adjust(p);
        List<PathwayResult> kept = new ArrayList<>();
        for (int i = 0; i < p.length; i++) {
            PathwayResult r = tested.get(i);
            if (r.up() + r.down() == 0) {
                continue;
            }
            kept.add(
                    new PathwayResult(
                            r.id(),
                            r.name(),
                            r.category(),
                            r.geneSize(),
                            r.metaboliteSize(),
                            r.geneHits(),
                            r.metaboliteHits(),
                            r.up(),
                            r.down(),
                            r.geneP(),
                            r.metaboliteP(),
                            r.p(),
                            q[i]));
        }
        kept.sort(
                Comparator.comparingDouble(PathwayResult::p)
                        .thenComparing(r -> -(r.up() + r.down()))
                        .thenComparing(PathwayResult::name));
        return kept;
    }

    private static List<Feature> concat(List<Feature> a, List<Feature> b) {
        List<Feature> all = new ArrayList<>(a);
        all.addAll(b);
        return all;
    }

    private static List<String> names(List<Feature> features) {
        return features.stream().map(Feature::name).sorted().toList();
    }
}

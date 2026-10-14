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
import com.bioinfo.omicsbridge.reactome.Compound;
import com.bioinfo.omicsbridge.reactome.Reaction;
import com.bioinfo.omicsbridge.reactome.ReactomeData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds the reactions where a differential gene and a differential metabolite meet.
 *
 * <p>Hub metabolites (water, ATP, H+, NAD+) take part in hundreds of reactions; a change in ATP
 * would connect it to every kinase and drown the real crossroads. A metabolite in more reactions
 * than the hub limit is therefore left out.
 */
public final class CrossroadFinder {

    private final ReactomeData data;

    /**
     * Creates the finder.
     *
     * @param data Reactome reactions
     */
    public CrossroadFinder(ReactomeData data) {
        this.data = data;
    }

    /**
     * Lists the crossroads.
     *
     * @param genes resolved genes; only the differential ones count
     * @param metabolites resolved metabolites; only the differential ones count
     * @param hubLimit largest number of reactions of a metabolite that may form a crossroad
     * @return crossroads, strongest first
     */
    public List<Crossroad> find(List<Feature> genes, List<Feature> metabolites, int hubLimit) {
        Map<String, Feature> geneHits = differential(genes);
        Map<String, Feature> metaboliteHits = differential(metabolites);
        metaboliteHits.values().removeIf(feature -> hub(feature.id(), hubLimit));
        Map<String, Crossroad> bySignature = new LinkedHashMap<>();
        if (geneHits.isEmpty() || metaboliteHits.isEmpty()) {
            return new ArrayList<>();
        }
        for (Reaction reaction : data.reactions()) {
            List<Participant> g = participants(reaction.genes(), geneHits);
            if (g.isEmpty()) {
                continue;
            }
            List<Participant> m = participants(reaction.metabolites(), metaboliteHits);
            if (m.isEmpty()) {
                continue;
            }
            double score = 0;
            for (Participant p : g) {
                score += Math.abs(p.log2FoldChange());
            }
            for (Participant p : m) {
                score += Math.abs(p.log2FoldChange());
            }
            String signature = ids(g) + "|" + ids(m);
            Crossroad known = bySignature.get(signature);
            if (known == null) {
                bySignature.put(
                        signature,
                        new Crossroad(
                                reaction.id(),
                                reaction.name(),
                                g,
                                m,
                                Agreement.of(g, m),
                                score,
                                List.of()));
            } else {
                bySignature.put(signature, known.withRelated(reaction.id()));
            }
        }
        List<Crossroad> crossroads = new ArrayList<>(bySignature.values());
        crossroads.sort(
                Comparator.comparingDouble(Crossroad::score)
                        .reversed()
                        .thenComparing(Crossroad::reactionId));
        return crossroads;
    }

    private static String ids(List<Participant> participants) {
        StringBuilder text = new StringBuilder();
        for (Participant p : participants) {
            text.append(p.id()).append(',');
        }
        return text.toString();
    }

    private boolean hub(String chebi, int hubLimit) {
        Compound compound = data.compound(chebi);
        return compound != null && compound.reactions() > hubLimit;
    }

    private static Map<String, Feature> differential(List<Feature> features) {
        Map<String, Feature> hits = new HashMap<>();
        for (Feature feature : features) {
            if (feature.differential()) {
                hits.put(feature.id(), feature);
            }
        }
        return hits;
    }

    private static List<Participant> participants(
            Iterable<String> members, Map<String, Feature> hits) {
        List<Participant> found = new ArrayList<>();
        for (String member : members) {
            Feature hit = hits.get(member);
            if (hit != null) {
                found.add(Participant.of(hit));
            }
        }
        found.sort(Comparator.comparing(Participant::name));
        return found;
    }
}

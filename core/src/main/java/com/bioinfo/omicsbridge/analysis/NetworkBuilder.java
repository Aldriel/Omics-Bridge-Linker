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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lays out the strongest crossroads as a three-column network: metabolites, reactions, genes.
 *
 * <p>Rows follow the barycenter heuristic of Sugiyama-style layered drawing: each metabolite and
 * gene is placed at the mean row of its reactions, then each reaction at the mean row of its
 * participants, which removes most edge crossings in two sweeps.
 */
public final class NetworkBuilder {

    /** Crossroads drawn by default; more would not be readable on a screen. */
    public static final int DEFAULT_LIMIT = 24;

    private static final int SWEEPS = 2;

    private NetworkBuilder() {}

    /**
     * Builds the network.
     *
     * @param crossroads crossroads, strongest first
     * @param limit largest number of reactions to draw
     * @return the network; empty when there is no crossroad
     */
    public static Network build(List<Crossroad> crossroads, int limit) {
        List<Crossroad> drawn = crossroads.subList(0, Math.min(limit, crossroads.size()));
        Map<String, Network.Node> metabolites = new LinkedHashMap<>();
        Map<String, Network.Node> genes = new LinkedHashMap<>();
        List<Network.Node> reactions = new ArrayList<>();
        List<Network.Edge> edges = new ArrayList<>();
        for (Crossroad c : drawn) {
            reactions.add(node(c.reactionId(), c.name(), Network.Kind.REACTION, 0));
            for (Participant p : c.metabolites()) {
                metabolites.putIfAbsent(
                        p.id(),
                        node(p.id(), p.name(), Network.Kind.METABOLITE, p.log2FoldChange()));
                edges.add(new Network.Edge(c.reactionId(), p.id()));
            }
            for (Participant p : c.genes()) {
                genes.putIfAbsent(
                        p.id(), node(p.id(), p.name(), Network.Kind.GENE, p.log2FoldChange()));
                edges.add(new Network.Edge(c.reactionId(), p.id()));
            }
        }
        Map<String, Double> row = new LinkedHashMap<>();
        rank(reactions, row, null, edges);
        for (int sweep = 0; sweep < SWEEPS; sweep++) {
            rank(new ArrayList<>(metabolites.values()), row, row, edges);
            rank(new ArrayList<>(genes.values()), row, row, edges);
            rank(reactions, row, row, edges);
        }
        List<Network.Node> nodes = new ArrayList<>();
        nodes.addAll(placed(new ArrayList<>(metabolites.values()), row));
        nodes.addAll(placed(reactions, row));
        nodes.addAll(placed(new ArrayList<>(genes.values()), row));
        return new Network(nodes, edges);
    }

    private static Network.Node node(String id, String label, Network.Kind kind, double fold) {
        return new Network.Node(id, label, kind, 0, fold);
    }

    /**
     * Orders one column by the mean row of its neighbours and writes the new rows. Without
     * neighbour rows the current order is kept. Ties keep the current order.
     */
    private static void rank(
            List<Network.Node> column,
            Map<String, Double> row,
            Map<String, Double> neighbours,
            List<Network.Edge> edges) {
        Map<String, Double> score = new LinkedHashMap<>();
        for (int i = 0; i < column.size(); i++) {
            String id = column.get(i).id();
            score.put(id, neighbours == null ? i : barycenter(id, neighbours, edges, i));
        }
        List<Network.Node> sorted = new ArrayList<>(column);
        sorted.sort(Comparator.comparingDouble(n -> score.get(n.id())));
        for (int i = 0; i < sorted.size(); i++) {
            row.put(sorted.get(i).id(), (double) i);
        }
    }

    private static double barycenter(
            String id, Map<String, Double> row, List<Network.Edge> edges, double fallback) {
        double sum = 0;
        int count = 0;
        for (Network.Edge edge : edges) {
            String other = null;
            if (edge.reaction().equals(id)) {
                other = edge.participant();
            } else if (edge.participant().equals(id)) {
                other = edge.reaction();
            }
            if (other != null && row.containsKey(other)) {
                sum += row.get(other);
                count++;
            }
        }
        return count == 0 ? fallback : sum / count;
    }

    private static List<Network.Node> placed(List<Network.Node> column, Map<String, Double> row) {
        List<Network.Node> out = new ArrayList<>();
        for (Network.Node n : column) {
            out.add(
                    new Network.Node(
                            n.id(),
                            n.label(),
                            n.kind(),
                            row.get(n.id()).intValue(),
                            n.log2FoldChange()));
        }
        out.sort(Comparator.comparingInt(Network.Node::row));
        return out;
    }
}

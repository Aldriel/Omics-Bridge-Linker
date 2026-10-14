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
 * Metabolite, reaction and gene network in three columns, ready to draw. The desktop canvas and
 * the web SVG both draw this same layout.
 *
 * @param nodes nodes with their column and row
 * @param edges links between a reaction and its metabolites and genes
 */
public record Network(List<Network.Node> nodes, List<Network.Edge> edges) {

    /** Kind of node, which is also its column. */
    public enum Kind {
        /** Left column. */
        METABOLITE,
        /** Middle column. */
        REACTION,
        /** Right column. */
        GENE
    }

    /**
     * A node.
     *
     * @param id symbol, {@code CHEBI:n} or reaction identifier
     * @param label text to draw
     * @param kind its column
     * @param row position from the top of its column, from 0
     * @param log2FoldChange fold change of a gene or metabolite; 0 for a reaction
     */
    public record Node(String id, String label, Kind kind, int row, double log2FoldChange) {}

    /**
     * A link from a reaction to one of its participants.
     *
     * @param reaction reaction node id
     * @param participant gene or metabolite node id
     */
    public record Edge(String reaction, String participant) {}

    /** Copies the lists so the record stays immutable. */
    public Network {
        nodes = List.copyOf(nodes);
        edges = List.copyOf(edges);
    }

    /** Rows of the tallest column. */
    public int height() {
        int[] counts = new int[Kind.values().length];
        for (Node node : nodes) {
            counts[node.kind().ordinal()]++;
        }
        int height = 0;
        for (int count : counts) {
            height = Math.max(height, count);
        }
        return height;
    }
}

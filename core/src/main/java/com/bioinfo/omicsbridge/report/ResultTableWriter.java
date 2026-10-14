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

package com.bioinfo.omicsbridge.report;

import com.bioinfo.omicsbridge.analysis.Crossroad;
import com.bioinfo.omicsbridge.analysis.Participant;
import com.bioinfo.omicsbridge.analysis.PathwayResult;
import com.bioinfo.omicsbridge.service.Analysis;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Tab-separated exports, with English headers and dots as decimal separators. */
public final class ResultTableWriter {

    /** Which table to export. */
    public enum Table {
        /** One row per enriched pathway. */
        PATHWAYS,
        /** One row per gene-metabolite crossroad. */
        CROSSROADS;

        /**
         * Reads a table name.
         *
         * @param name "pathways" or "crossroads", any case; anything else is PATHWAYS
         * @return the table
         */
        public static Table parse(String name) {
            return "crossroads".equalsIgnoreCase(name) ? CROSSROADS : PATHWAYS;
        }
    }

    private ResultTableWriter() {}

    /**
     * Writes one table.
     *
     * @param analysis the result
     * @param table which table
     * @return UTF-8 bytes
     */
    public static byte[] write(Analysis analysis, Table table) {
        String text = table == Table.CROSSROADS ? crossroads(analysis) : pathways(analysis);
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static String pathways(Analysis analysis) {
        StringBuilder text = new StringBuilder();
        text.append("pathway_id\tpathway\tcategory\tgenes_in_pathway\tmetabolites_in_pathway\t");
        text.append("gene_hits\tmetabolite_hits\tup\tdown\tgene_p\tmetabolite_p\tjoint_p\tq\n");
        for (PathwayResult r : analysis.pathways()) {
            text.append(r.id()).append('\t');
            text.append(clean(r.name())).append('\t');
            text.append(clean(r.category())).append('\t');
            text.append(r.geneSize()).append('\t');
            text.append(r.metaboliteSize()).append('\t');
            text.append(clean(String.join(";", r.geneHits()))).append('\t');
            text.append(clean(String.join(";", r.metaboliteHits()))).append('\t');
            text.append(r.up()).append('\t');
            text.append(r.down()).append('\t');
            text.append(scientific(r.geneP())).append('\t');
            text.append(scientific(r.metaboliteP())).append('\t');
            text.append(scientific(r.p())).append('\t');
            text.append(scientific(r.q())).append('\n');
        }
        return text.toString();
    }

    private static String crossroads(Analysis analysis) {
        StringBuilder text = new StringBuilder();
        text.append("reaction_id\treaction\tgenes\tmetabolites\tagreement\tscore\t");
        text.append("related_reactions\n");
        for (Crossroad c : analysis.crossroads()) {
            text.append(c.reactionId()).append('\t');
            text.append(clean(c.name())).append('\t');
            text.append(clean(participants(c.genes()))).append('\t');
            text.append(clean(participants(c.metabolites()))).append('\t');
            text.append(c.agreement()).append('\t');
            text.append(String.format(Locale.ROOT, "%.3f", c.score())).append('\t');
            text.append(String.join(";", c.related())).append('\n');
        }
        return text.toString();
    }

    /** "LDHA (+2.80); PKM (+1.60)". */
    static String participants(List<Participant> participants) {
        return participants.stream()
                .map(p -> p.name() + String.format(Locale.ROOT, " (%+.2f)", p.log2FoldChange()))
                .collect(Collectors.joining("; "));
    }

    private static String scientific(double value) {
        return String.format(Locale.ROOT, "%.3e", value);
    }

    private static String clean(String value) {
        return value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }
}

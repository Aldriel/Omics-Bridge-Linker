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

package com.bioinfo.omicsbridge.example;

import com.bioinfo.omicsbridge.reactome.Pathway;
import com.bioinfo.omicsbridge.reactome.ReactomeData;
import com.bioinfo.omicsbridge.service.Study;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeSet;

/**
 * Simulated study of tumour cells under hypoxia: the Warburg shift. It is generated, not
 * measured, and every interface says so.
 *
 * <p>Glycolysis genes and the lactate exporter go up, the citric acid cycle goes down; lactate,
 * succinate and 2-hydroxyglutarate accumulate while glucose, citrate and aspartate fall. The
 * identifiers deliberately mix formats (Ensembl with version, UniProt, alias, HMDB, KEGG, ChEBI,
 * names) and include a few unknown rows, to show the resolution at work. Hundreds of unchanged
 * genes and metabolites form the measured background, as in a real experiment.
 */
public final class WarburgStudy {

    /** Identifier of the example in the REST API. */
    public static final String ID = "warburg-hypoxia";

    /** Name of the simulated gene table, in the DESeq2 layout. */
    public static final String GENES_FILE = "warburg_genes_DESeq2.tsv";

    /** Name of the simulated metabolite table, in the MetaboAnalyst layout. */
    public static final String METABOLITES_FILE = "warburg_metabolites.csv";

    private static final long SEED = 2026;

    /** Identifier, log2 fold change and adjusted p-value of the differential genes. */
    private static final Object[][] GENES = {
        {"ENSG00000134333.14", 2.8, 1e-15}, // LDHA, by its Ensembl id
        {"GLUT1", 2.5, 1e-12}, // SLC2A1, by an alias
        {"HK2", 2.1, 1e-9},
        {"P14618", 1.6, 1e-6}, // PKM, by its UniProt accession
        {"PFKFB3", 1.8, 2e-6},
        {"PGK1", 1.5, 1e-7},
        {"ENO1", 1.3, 4e-5},
        {"ALDOA", 1.2, 3e-4},
        {"GPI", 1.1, 2e-3},
        {"SLC16A3", 2.0, 5e-8},
        {"PDK1", 2.2, 1e-8},
        {"CA9", 3.1, 1e-14},
        {"VEGFA", 2.6, 1e-11},
        {"EGLN3", 2.0, 3e-7},
        {"SLC2A3", 1.9, 1e-9},
        {"PFKP", 1.4, 1e-5},
        {"SDHB", -1.3, 1e-4},
        {"ACO2", -1.1, 2e-3},
        {"OGDH", -1.0, 4e-3},
        {"IDH3A", -1.2, 1e-3},
        {"CS", -1.05, 1e-2},
        {"FH", -1.1, 1e-2},
        {"GOT2", -1.2, 3e-3},
        {"PDHA1", -0.7, 3e-2},
        {"HIF1A", 0.4, 0.2},
        {"LOC105379", 1.9, 1e-4},
        {"novel_transcript_7", -2.2, 1e-5},
    };

    /** Identifier, log2 fold change and adjusted p-value of the metabolites. */
    private static final Object[][] METABOLITES = {
        {"HMDB0000190", 2.4, 1e-8}, // L-lactic acid
        {"C00022", 1.1, 4e-3}, // pyruvate, KEGG
        {"Succinic acid", 1.9, 1e-4},
        {"L-2-hydroxyglutarate", 1.6, 2e-3},
        {"Glucose 6-phosphate", 1.3, 1e-2},
        {"Phosphoenolpyruvate", 1.0, 3e-2},
        {"L-Alanine", 1.05, 2e-2},
        {"Glucose", -1.5, 1e-5},
        {"Citric acid", -1.2, 3e-3},
        {"HMDB0000208", -1.1, 6e-3}, // 2-oxoglutarate
        {"L-Glutamine", -1.3, 1e-3},
        {"CHEBI:29806", -1.0, 2e-2}, // fumarate
        {"L-Aspartic acid", -1.1, 1e-2},
        {"Unknown m/z 245.0921", 2.0, 1e-3},
        {"L-Serine", 0.3, 0.4},
        {"Glycine", -0.2, 0.6},
        {"L-Leucine", 0.1, 0.8},
        {"L-Isoleucine", 0.15, 0.7},
        {"L-Valine", -0.1, 0.9},
        {"L-Proline", 0.2, 0.5},
        {"L-Arginine", -0.3, 0.3},
        {"L-Lysine", 0.05, 0.95},
        {"L-Methionine", 0.25, 0.4},
        {"L-Histidine", -0.15, 0.7},
        {"L-Tryptophan", 0.1, 0.8},
        {"L-Tyrosine", -0.05, 0.9},
        {"L-Phenylalanine", 0.2, 0.6},
        {"L-Threonine", -0.2, 0.5},
        {"Taurine", 0.4, 0.2},
        {"Creatine", -0.3, 0.4},
        {"Creatinine", 0.1, 0.9},
        {"Hypoxanthine", 0.6, 0.08},
        {"Inosine", 0.3, 0.5},
        {"Adenosine", -0.2, 0.6},
        {"Choline", 0.1, 0.8},
        {"Glycerol", 0.2, 0.7},
        {"Cholesterol", -0.1, 0.9},
        {"L-Glutamate", 0.5, 0.06},
        {"Oxaloacetate", -0.4, 0.2},
        {"Malate", -0.6, 0.07},
        {"Urea", 0.1, 0.9},
        {"Uric acid", 0.2, 0.6},
        {"Putrescine", 0.3, 0.4},
        {"Spermidine", -0.2, 0.5},
    };

    private WarburgStudy() {}

    /** The study, ready for the service. */
    public static Study study() {
        return new Study(GENES_FILE, genesText(), METABOLITES_FILE, metabolitesText(), true);
    }

    /**
     * Gene table in the DESeq2 layout, with about 500 unchanged genes drawn from Reactome.
     *
     * @return tab-separated text
     */
    public static String genesText() {
        StringBuilder text = new StringBuilder();
        text.append("gene_id\tbaseMean\tlog2FoldChange\tlfcSE\tpvalue\tpadj\n");
        SplittableRandom random = new SplittableRandom(SEED);
        for (Object[] row : GENES) {
            geneRow(text, (String) row[0], (double) row[1], (double) row[2], random);
        }
        List<String> background = backgroundGenes();
        for (String symbol : background) {
            double fold = (random.nextDouble() - 0.5) * 1.2;
            double p = 0.2 + random.nextDouble() * 0.8;
            geneRow(text, symbol, fold, p, random);
        }
        text.append("ZNF_FILTERED\t3.1\tNA\tNA\tNA\tNA\n");
        return text.toString();
    }

    /**
     * Metabolite table in the MetaboAnalyst layout.
     *
     * @return comma-separated text
     */
    public static String metabolitesText() {
        StringBuilder text = new StringBuilder("Compound,log2(FC),raw.pval,FDR\n");
        for (Object[] row : METABOLITES) {
            double p = (double) row[2];
            text.append('"')
                    .append(row[0])
                    .append("\",")
                    .append(format((double) row[1]))
                    .append(',')
                    .append(format(p / 4))
                    .append(',')
                    .append(format(p))
                    .append('\n');
        }
        return text.toString();
    }

    /** Every 20th gene of the human pathways, skipping those already listed. */
    static List<String> backgroundGenes() {
        Set<String> all = new TreeSet<>();
        for (Pathway pathway : ReactomeData.shipped().pathways()) {
            all.addAll(pathway.genes());
        }
        Set<String> listed = new TreeSet<>();
        for (Object[] row : GENES) {
            listed.add((String) row[0]);
        }
        List<String> background = new ArrayList<>();
        int index = 0;
        for (String symbol : all) {
            if (index++ % 20 == 0 && !listed.contains(symbol)) {
                background.add(symbol);
            }
        }
        return background;
    }

    private static void geneRow(
            StringBuilder text, String id, double fold, double p, SplittableRandom random) {
        double baseMean = 50 + random.nextDouble() * 5000;
        text.append(id)
                .append('\t')
                .append(format(baseMean))
                .append('\t')
                .append(format(fold))
                .append('\t')
                .append(format(0.1 + random.nextDouble() * 0.2))
                .append('\t')
                .append(format(p / 5))
                .append('\t')
                .append(format(p))
                .append('\n');
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.4g", value);
    }
}

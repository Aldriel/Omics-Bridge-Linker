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

package com.bioinfo.omicsbridge.reactome;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * Human Reactome as shipped with the application, built by {@code tools/reactome/build-data.mjs}
 * from Reactome (CC BY 4.0), ChEBI (CC BY 4.0) and HGNC (CC0).
 *
 * <p>The shipped data are read once, on first use, by a lazy holder. Tests build small instances
 * with {@link #of}.
 */
public final class ReactomeData {

    private static final String FOLDER = "/com/bioinfo/omicsbridge/reactome/";

    private final List<Pathway> pathways;
    private final List<Reaction> reactions;
    private final Map<String, Compound> compounds;
    private final Map<String, String> geneKeys;
    private final Map<String, String> metaboliteKeys;

    private ReactomeData(
            List<Pathway> pathways,
            List<Reaction> reactions,
            Map<String, Compound> compounds,
            Map<String, String> geneKeys,
            Map<String, String> metaboliteKeys) {
        this.pathways = List.copyOf(pathways);
        this.reactions = List.copyOf(reactions);
        this.compounds = Map.copyOf(compounds);
        this.geneKeys = Map.copyOf(geneKeys);
        this.metaboliteKeys = Map.copyOf(metaboliteKeys);
    }

    /** Holder idiom: the tables are read when {@link #shipped()} is first called. */
    private static final class Shipped {
        static final ReactomeData INSTANCE = load();
    }

    /** The human Reactome data shipped in the jar. */
    public static ReactomeData shipped() {
        return Shipped.INSTANCE;
    }

    /**
     * Builds data from explicit tables, for tests and for other species later.
     *
     * @param pathways pathways
     * @param reactions reactions
     * @param compounds small molecules
     * @param geneKeys upper-case gene identifier to HGNC symbol
     * @param metaboliteKeys metabolite key (CHEBI:n, HMDB…, C…, lower-case name) to CHEBI:n
     * @return the data
     */
    public static ReactomeData of(
            List<Pathway> pathways,
            List<Reaction> reactions,
            List<Compound> compounds,
            Map<String, String> geneKeys,
            Map<String, String> metaboliteKeys) {
        Map<String, Compound> byId = new HashMap<>();
        for (Compound compound : compounds) {
            byId.put(compound.id(), compound);
        }
        return new ReactomeData(pathways, reactions, byId, geneKeys, metaboliteKeys);
    }

    /** Lowest-level human pathways. */
    public List<Pathway> pathways() {
        return pathways;
    }

    /** Reactions with at least one protein and one small molecule. */
    public List<Reaction> reactions() {
        return reactions;
    }

    /**
     * A small molecule.
     *
     * @param id {@code CHEBI:n}
     * @return the compound, or null when Reactome does not know it
     */
    public Compound compound(String id) {
        return compounds.get(id);
    }

    /**
     * HGNC symbol of a normalised gene key.
     *
     * @param key upper-case symbol, alias, Ensembl gene or UniProt accession
     * @return the approved symbol, or null
     */
    public String gene(String key) {
        return geneKeys.get(key);
    }

    /**
     * ChEBI identifier of a normalised metabolite key.
     *
     * @param key {@code CHEBI:n}, {@code HMDB0000190}, {@code C00186} or a lower-case name
     * @return {@code CHEBI:n}, or null
     */
    public String metabolite(String key) {
        return metaboliteKeys.get(key);
    }

    private static ReactomeData load() {
        List<Pathway> pathways = new ArrayList<>();
        for (String[] row : table("pathways.tsv.gz")) {
            pathways.add(
                    new Pathway(row[0], row[1], row[2], set(row[3], ""), set(row[4], "CHEBI:")));
        }
        List<Reaction> reactions = new ArrayList<>();
        for (String[] row : table("reactions.tsv.gz")) {
            reactions.add(new Reaction(row[0], row[1], set(row[2], ""), set(row[3], "CHEBI:")));
        }
        List<Compound> compounds = new ArrayList<>();
        for (String[] row : table("compounds.tsv.gz")) {
            compounds.add(new Compound("CHEBI:" + row[0], row[1], Integer.parseInt(row[2])));
        }
        Map<String, String> genes = new HashMap<>();
        for (String[] row : table("genes.tsv.gz")) {
            genes.put(row[0], row[1]);
        }
        Map<String, String> metabolites = new HashMap<>();
        for (String[] row : table("metabolites.tsv.gz")) {
            metabolites.put(row[0], "CHEBI:" + row[1]);
        }
        return of(pathways, reactions, compounds, genes, metabolites);
    }

    /** Rows of a shipped gzip table, without its header. Empty cells are kept. */
    static List<String[]> table(String name) {
        InputStream raw = ReactomeData.class.getResourceAsStream(FOLDER + name);
        if (raw == null) {
            throw new IllegalStateException("Missing resource " + name);
        }
        return read(raw);
    }

    /** Rows of a gzip stream, without its header. */
    static List<String[]> read(InputStream raw) {
        List<String[]> rows = new ArrayList<>();
        try (BufferedReader reader =
                new BufferedReader(
                        new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8))) {
            reader.readLine();
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isEmpty()) {
                    rows.add(line.split("\t", -1));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return rows;
    }

    private static Set<String> set(String cell, String prefix) {
        if (cell.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> values = new LinkedHashSet<>();
        Arrays.stream(cell.split(",")).forEach(value -> values.add(prefix + value));
        return values;
    }
}

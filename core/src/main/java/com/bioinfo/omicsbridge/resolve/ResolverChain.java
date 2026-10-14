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

package com.bioinfo.omicsbridge.resolve;

import com.bioinfo.omicsbridge.reactome.ReactomeData;

import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Chain of responsibility over identifier rules. Each rule that recognises the format offers its
 * key to the lookup table; the first key the table knows wins. An Ensembl id that Reactome does
 * not know therefore still gets a chance as a symbol, which costs nothing and never matches.
 */
public final class ResolverChain {

    /**
     * A resolved identifier.
     *
     * @param id HGNC symbol or {@code CHEBI:n}
     * @param rule name of the rule that recognised it
     */
    public record Resolved(String id, String rule) {}

    private final List<? extends IdentifierRule> rules;
    private final UnaryOperator<String> lookup;

    /**
     * Builds a chain.
     *
     * @param rules rules, in the order they are tried
     * @param lookup table from key to identity; returns null for an unknown key
     */
    public ResolverChain(List<? extends IdentifierRule> rules, UnaryOperator<String> lookup) {
        this.rules = List.copyOf(rules);
        this.lookup = lookup;
    }

    /** Chain for gene identifiers: Ensembl, UniProt, then symbols and aliases. */
    public static ResolverChain genes(ReactomeData data) {
        return new ResolverChain(List.of(GeneRule.values()), data::gene);
    }

    /** Chain for metabolite identifiers: ChEBI, HMDB, KEGG, then names. */
    public static ResolverChain metabolites(ReactomeData data) {
        return new ResolverChain(List.of(MetaboliteRule.values()), data::metabolite);
    }

    /**
     * Resolves one identifier.
     *
     * @param raw identifier as typed
     * @return the identity, or null when no rule finds it
     */
    public Resolved resolve(String raw) {
        String clean = raw == null ? "" : raw.trim();
        for (IdentifierRule rule : rules) {
            String key = rule.key(clean);
            if (key == null) {
                continue;
            }
            String id = lookup.apply(key);
            if (id != null) {
                return new Resolved(id, rule.name());
            }
        }
        return null;
    }
}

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.bioinfo.omicsbridge.reactome.ReactomeData;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class ResolverChainTest {

    private static final ResolverChain GENES = ResolverChain.genes(ReactomeData.shipped());
    private static final ResolverChain METABOLITES =
            ResolverChain.metabolites(ReactomeData.shipped());

    @Test
    void geneRulesNormaliseTheirFormat() {
        assertEquals("ENSG00000134333", GeneRule.ENSEMBL.key("ensg00000134333.14"));
        assertNull(GeneRule.ENSEMBL.key("ENSG123"));
        assertEquals("P00338", GeneRule.UNIPROT.key("p00338-3"));
        assertEquals("A0A075B6P5", GeneRule.UNIPROT.key("A0A075B6P5"));
        assertNull(GeneRule.UNIPROT.key("LDHA"));
        assertEquals("LDHA", GeneRule.SYMBOL.key("ldha"));
        assertNull(GeneRule.SYMBOL.key(""));
    }

    @Test
    void metaboliteRulesNormaliseTheirFormat() {
        assertEquals("CHEBI:422", MetaboliteRule.CHEBI.key("chebi: 422"));
        assertNull(MetaboliteRule.CHEBI.key("422"));
        assertEquals("HMDB0000190", MetaboliteRule.HMDB.key("HMDB00190"));
        assertEquals("HMDB0000190", MetaboliteRule.HMDB.key("hmdb0000190"));
        assertNull(MetaboliteRule.HMDB.key("HMDB12"));
        assertEquals("C00186", MetaboliteRule.KEGG.key("cpd:c00186"));
        assertNull(MetaboliteRule.KEGG.key("C186"));
        assertEquals("l-lactic acid", MetaboliteRule.NAME.key("  L-Lactic   Acid "));
        assertNull(MetaboliteRule.NAME.key(""));
    }

    @Test
    void resolvesEveryGeneFormatOnTheShippedData() {
        assertEquals(new ResolverChain.Resolved("LDHA", "SYMBOL"), GENES.resolve("LDHA"));
        assertEquals(
                new ResolverChain.Resolved("LDHA", "ENSEMBL"),
                GENES.resolve("ENSG00000134333.14"));
        assertEquals(new ResolverChain.Resolved("PKM", "UNIPROT"), GENES.resolve("P14618"));
        assertEquals("SLC2A1", GENES.resolve("GLUT1").id());
        assertEquals("PKM", GENES.resolve(" pkm2 ").id());
        assertNull(GENES.resolve("LOC105379"));
        assertNull(GENES.resolve(null));
    }

    @Test
    void resolvesEveryMetaboliteFormatOnTheShippedData() {
        String lactate = METABOLITES.resolve("CHEBI:422").id();
        assertEquals(lactate, METABOLITES.resolve("HMDB0000190").id());
        assertEquals(lactate, METABOLITES.resolve("HMDB00190").id());
        assertEquals(lactate, METABOLITES.resolve("C00186").id());
        assertEquals(lactate, METABOLITES.resolve("Lactate").id());
        assertEquals(lactate, METABOLITES.resolve("L-lactic acid").id());
        assertEquals(lactate, METABOLITES.resolve("CHEBI:16651").id());
        assertEquals("HMDB", METABOLITES.resolve("HMDB0000190").rule());
        assertEquals("NAME", METABOLITES.resolve("succinic acid").rule());
        assertEquals(
                METABOLITES.resolve("succinic acid").id(), METABOLITES.resolve("C00042").id());
        assertNull(METABOLITES.resolve("Unknown m/z 245.0921"));
    }

    @Test
    void aKnownFormatThatTheTableLacksFallsThroughToTheNextRule() {
        ResolverChain chain =
                new ResolverChain(
                        List.of(GeneRule.values()), Map.of("ENSG00000000001", "NAMED")::get);
        assertEquals("NAMED", chain.resolve("ENSG00000000001").id());
        ResolverChain bySymbol =
                new ResolverChain(List.of(GeneRule.values()), Map.of("P00338", "X")::get);
        assertEquals("UNIPROT", bySymbol.resolve("P00338").rule());
        assertNull(bySymbol.resolve("ENSG00000000002"));
    }
}

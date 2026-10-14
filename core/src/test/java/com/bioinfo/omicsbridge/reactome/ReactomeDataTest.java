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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.GZIPOutputStream;

class ReactomeDataTest {

    private static final ReactomeData DATA = ReactomeData.shipped();

    @Test
    void theShippedDataCoverHumanReactome() {
        assertSame(DATA, ReactomeData.shipped());
        assertTrue(DATA.pathways().size() > 2000, "pathways");
        assertTrue(DATA.reactions().size() > 8000, "reactions");
        Pathway glycolysis =
                DATA.pathways().stream()
                        .filter(p -> p.id().equals("R-HSA-70171"))
                        .findFirst()
                        .orElseThrow();
        assertEquals("Glycolysis", glycolysis.name());
        assertEquals("Metabolism", glycolysis.category());
        assertTrue(glycolysis.genes().containsAll(Set.of("HK2", "PKM", "GAPDH")));
        assertTrue(glycolysis.metabolites().contains("CHEBI:15361"), "pyruvate");
    }

    @Test
    void ldhJoinsLdhaToLactateAndPyruvate() {
        Reaction ldh =
                DATA.reactions().stream()
                        .filter(r -> r.id().equals("R-HSA-71849"))
                        .findFirst()
                        .orElseThrow();
        assertTrue(ldh.genes().contains("LDHA"));
        assertTrue(ldh.metabolites().contains(DATA.metabolite("HMDB0000190")));
        assertTrue(ldh.metabolites().contains("CHEBI:15361"));
    }

    @Test
    void hubsTakePartInHundredsOfReactions() {
        Compound atp = DATA.compound(DATA.metabolite("atp"));
        assertTrue(atp.reactions() > 1000);
        Compound lactate = DATA.compound(DATA.metabolite("lactate"));
        assertTrue(lactate.reactions() < 50);
        assertEquals("pyruvate", DATA.compound("CHEBI:15361").name());
        assertNull(DATA.compound("CHEBI:0"));
    }

    @Test
    void protonationFormsShareOneIdentity() {
        assertEquals(DATA.metabolite("CHEBI:422"), DATA.metabolite("CHEBI:16651"));
        assertEquals(DATA.metabolite("succinic acid"), DATA.metabolite("succinate"));
    }

    @Test
    void everyPathwayMemberHasAKnownIdentity() {
        Set<String> chebi = new HashSet<>();
        DATA.pathways().forEach(p -> chebi.addAll(p.metabolites()));
        for (String id : chebi) {
            assertNotNull(DATA.compound(id), id);
        }
        assertEquals("LDHA", DATA.gene("LDHA"));
        assertNull(DATA.gene("NOT_A_GENE"));
    }

    @Test
    void recordsAreImmutableCopies() {
        Set<String> genes = new HashSet<>(Set.of("A"));
        Pathway pathway = new Pathway("R", "n", "c", genes, Set.of());
        genes.add("B");
        assertEquals(Set.of("A"), pathway.genes());
        assertThrows(UnsupportedOperationException.class, () -> pathway.genes().add("C"));
        Reaction reaction = new Reaction("R", "n", genes, Set.of("CHEBI:1"));
        assertEquals(2, reaction.genes().size());
    }

    @Test
    void readsAGzipTableAndSkipsItsHeaderAndBlankLines() throws IOException {
        List<String[]> rows = ReactomeData.read(gzip("h1\th2\na\t\n\nb\tc\n"));
        assertEquals(2, rows.size());
        assertEquals("", rows.get(0)[1]);
        assertEquals("c", rows.get(1)[1]);
    }

    @Test
    void aBrokenStreamOrAMissingResourceFails() {
        assertThrows(
                UncheckedIOException.class,
                () -> ReactomeData.read(new ByteArrayInputStream(new byte[] {1, 2, 3})));
        assertThrows(IllegalStateException.class, () -> ReactomeData.table("missing.tsv.gz"));
    }

    private static ByteArrayInputStream gzip(String text) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
            zip.write(text.getBytes(StandardCharsets.UTF_8));
        }
        return new ByteArrayInputStream(out.toByteArray());
    }
}

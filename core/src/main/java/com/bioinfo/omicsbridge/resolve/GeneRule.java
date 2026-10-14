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

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Gene identifier formats, tried in declaration order. */
public enum GeneRule implements IdentifierRule {

    /** Ensembl gene, with or without its version: ENSG00000134333.14. */
    ENSEMBL {
        @Override
        public String key(String raw) {
            Matcher m = ENSEMBL_ID.matcher(raw);
            return m.matches() ? m.group(1).toUpperCase(Locale.ROOT) : null;
        }
    },

    /** UniProt accession, isoform suffix dropped: P00338-3 becomes P00338. */
    UNIPROT {
        @Override
        public String key(String raw) {
            Matcher m = UNIPROT_ID.matcher(raw.toUpperCase(Locale.ROOT));
            return m.matches() ? m.group(1) : null;
        }
    },

    /** Approved HGNC symbol, previous symbol or alias (GLUT1 becomes SLC2A1). */
    SYMBOL {
        @Override
        public String key(String raw) {
            return raw.isEmpty() ? null : raw.toUpperCase(Locale.ROOT);
        }
    };

    private static final Pattern ENSEMBL_ID =
            Pattern.compile("(ENSG\\d{11})(\\.\\d+)?", Pattern.CASE_INSENSITIVE);

    /** UniProt accession grammar from uniprot.org/help/accession_numbers. */
    private static final Pattern UNIPROT_ID =
            Pattern.compile(
                    "([OPQ][0-9][A-Z0-9]{3}[0-9]|[A-NR-Z][0-9](?:[A-Z][A-Z0-9]{2}[0-9]){1,2})"
                            + "(-\\d+)?");
}

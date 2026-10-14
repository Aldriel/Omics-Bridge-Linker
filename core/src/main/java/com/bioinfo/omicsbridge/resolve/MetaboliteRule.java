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

/** Metabolite identifier formats, tried in declaration order. */
public enum MetaboliteRule implements IdentifierRule {

    /** ChEBI: CHEBI:422. */
    CHEBI {
        @Override
        public String key(String raw) {
            Matcher m = CHEBI_ID.matcher(raw);
            return m.matches() ? "CHEBI:" + m.group(1) : null;
        }
    },

    /** HMDB, old five-digit or current seven-digit form: HMDB00190 and HMDB0000190. */
    HMDB {
        @Override
        public String key(String raw) {
            Matcher m = HMDB_ID.matcher(raw);
            if (!m.matches()) {
                return null;
            }
            String digits = m.group(1);
            return "HMDB" + "0".repeat(Math.max(0, 7 - digits.length())) + digits;
        }
    },

    /** KEGG COMPOUND, with or without the "cpd:" prefix: C00186. */
    KEGG {
        @Override
        public String key(String raw) {
            Matcher m = KEGG_ID.matcher(raw);
            return m.matches() ? m.group(1).toUpperCase(Locale.ROOT) : null;
        }
    },

    /** Common or systematic name, case and spacing ignored: "L-Lactic acid". */
    NAME {
        @Override
        public String key(String raw) {
            String name = raw.replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
            return name.isEmpty() ? null : name;
        }
    };

    private static final Pattern CHEBI_ID =
            Pattern.compile("CHEBI:\\s*(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern HMDB_ID =
            Pattern.compile("HMDB(\\d{5,7})", Pattern.CASE_INSENSITIVE);
    private static final Pattern KEGG_ID =
            Pattern.compile("(?:cpd:)?(C\\d{5})", Pattern.CASE_INSENSITIVE);
}

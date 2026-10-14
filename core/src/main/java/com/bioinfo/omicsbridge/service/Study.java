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

package com.bioinfo.omicsbridge.service;

/**
 * The two tables of one study. Either may be missing: one layer alone still gives an enrichment,
 * but crossroads need both.
 *
 * @param genesFile name of the gene table, blank when absent
 * @param genesText gene table, or null
 * @param metabolitesFile name of the metabolite table, blank when absent
 * @param metabolitesText metabolite table, or null
 * @param simulated true for the built-in demonstration
 */
public record Study(
        String genesFile,
        String genesText,
        String metabolitesFile,
        String metabolitesText,
        boolean simulated) {

    /** Replaces null names by blanks. */
    public Study {
        genesFile = genesFile == null ? "" : genesFile;
        metabolitesFile = metabolitesFile == null ? "" : metabolitesFile;
    }

    /** An empty study. */
    public static Study empty() {
        return new Study("", null, "", null, false);
    }

    /** Whether at least one table is present. */
    public boolean hasTable() {
        return genesText != null || metabolitesText != null;
    }

    /** Same study with another gene table; the demonstration flag is cleared. */
    public Study withGenes(String file, String text) {
        return new Study(file, text, metabolitesFile, metabolitesText, false);
    }

    /** Same study with another metabolite table; the demonstration flag is cleared. */
    public Study withMetabolites(String file, String text) {
        return new Study(genesFile, genesText, file, text, false);
    }
}

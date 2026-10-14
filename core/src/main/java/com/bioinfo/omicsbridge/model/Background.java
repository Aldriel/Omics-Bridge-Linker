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

package com.bioinfo.omicsbridge.model;

/** Population against which the enrichment is computed. */
public enum Background {
    /** Every gene and metabolite that Reactome places in a human pathway. */
    REACTOME,
    /**
     * Only the features present in the uploaded tables. This is the fairer choice when the tables
     * list every measured feature, significant or not, because an assay never covers all of
     * Reactome.
     */
    MEASURED
}

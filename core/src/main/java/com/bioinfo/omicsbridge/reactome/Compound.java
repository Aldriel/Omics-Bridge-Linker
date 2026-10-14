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

/**
 * A small molecule of Reactome. Its protonation forms (lactic acid, lactate) are merged under the
 * form Reactome uses most.
 *
 * @param id {@code CHEBI:n}
 * @param name ChEBI name
 * @param reactions number of human reactions it takes part in; ATP and water exceed a thousand
 */
public record Compound(String id, String name, int reactions) {}

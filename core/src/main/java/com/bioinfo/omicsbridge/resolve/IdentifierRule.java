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

/**
 * One link of a {@link ResolverChain}: it recognises one identifier format and turns it into the
 * key of the lookup table.
 */
public interface IdentifierRule {

    /** Stable name shown to the user, such as ENSEMBL or HMDB. */
    String name();

    /**
     * Normalised lookup key.
     *
     * @param raw identifier as typed, already trimmed
     * @return the key, or null when the identifier does not have this rule's format
     */
    String key(String raw);
}

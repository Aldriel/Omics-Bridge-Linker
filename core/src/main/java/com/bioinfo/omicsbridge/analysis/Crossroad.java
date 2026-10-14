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

package com.bioinfo.omicsbridge.analysis;

import java.util.ArrayList;
import java.util.List;

/**
 * A reaction where a differential enzyme or transporter meets a differential metabolite: the
 * place where the two omics layers tell the same story.
 *
 * @param reactionId Reactome identifier
 * @param name reaction name
 * @param genes differential genes of the reaction
 * @param metabolites differential metabolites of the reaction, hubs excluded
 * @param agreement how their fold changes line up
 * @param score sum of the absolute log2 fold changes; larger is a stronger crossroad
 * @param related other reactions with exactly the same differential participants, such as the
 *     reverse reaction or the same step in another compartment
 */
public record Crossroad(
        String reactionId,
        String name,
        List<Participant> genes,
        List<Participant> metabolites,
        Agreement agreement,
        double score,
        List<String> related) {

    /** Copies the lists so the record stays immutable. */
    public Crossroad {
        genes = List.copyOf(genes);
        metabolites = List.copyOf(metabolites);
        related = List.copyOf(related);
    }

    /** Same crossroad with one more related reaction. */
    public Crossroad withRelated(String reaction) {
        List<String> more = new ArrayList<>(related);
        more.add(reaction);
        return new Crossroad(reactionId, name, genes, metabolites, agreement, score, more);
    }
}

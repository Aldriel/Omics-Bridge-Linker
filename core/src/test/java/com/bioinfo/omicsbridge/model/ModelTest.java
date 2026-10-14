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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ModelTest {

    @Test
    void languageDefaultsToEnglish() {
        assertEquals(Language.FR, Language.parse("fr-CA"));
        assertEquals(Language.FR, Language.parse("FR"));
        assertEquals(Language.EN, Language.parse("en"));
        assertEquals(Language.EN, Language.parse(null));
        assertEquals(Language.EN, Language.parse("de"));
    }

    @Test
    void directionFollowsTheSign() {
        assertEquals(Direction.UP, Direction.of(0.1));
        assertEquals(Direction.DOWN, Direction.of(-2));
        assertEquals(Direction.UNCHANGED, Direction.of(0));
    }

    @Test
    void defaultsAreTheUsualThresholds() {
        AnalysisSettings settings = AnalysisSettings.defaults();
        assertEquals(0.05, settings.maxAdjustedP());
        assertEquals(1.0, settings.minAbsLog2FoldChange());
        assertEquals(Background.REACTOME, settings.background());
        assertEquals(150, settings.hubLimit());
    }

    @Test
    void differentialNeedsBothThresholds() {
        AnalysisSettings settings = AnalysisSettings.defaults();
        assertTrue(settings.differential(1.0, 0.05));
        assertTrue(settings.differential(-3, 1e-9));
        assertFalse(settings.differential(0.99, 1e-9));
        assertFalse(settings.differential(4, 0.051));
    }

    @Test
    void outOfRangeSettingsCarryTheirCode() {
        assertEquals("P_VALUE", code(0, 1, 150));
        assertEquals("P_VALUE", code(1.5, 1, 150));
        assertEquals("P_VALUE", code(Double.NaN, 1, 150));
        assertEquals("FOLD_CHANGE", code(0.05, -1, 150));
        assertEquals("FOLD_CHANGE", code(0.05, 21, 150));
        assertEquals("FOLD_CHANGE", code(0.05, Double.NaN, 150));
        assertEquals("HUB_LIMIT", code(0.05, 1, 0));
        assertEquals("HUB_LIMIT", code(0.05, 1, 100_001));
    }

    @Test
    void aMissingBackgroundIsReactome() {
        assertEquals(
                Background.REACTOME, new AnalysisSettings(0.1, 0, null, 10).background());
        assertEquals(
                Background.MEASURED,
                new AnalysisSettings(1, 20, Background.MEASURED, 100_000).background());
    }

    @Test
    void featureDirection() {
        Feature up = new Feature(Omics.GENE, "x", "X", "X", "SYMBOL", 2, 0.01, true);
        assertEquals(Direction.UP, up.direction());
    }

    private static String code(double p, double fold, int hubs) {
        return assertThrows(
                        IllegalArgumentException.class,
                        () -> new AnalysisSettings(p, fold, Background.REACTOME, hubs))
                .getMessage();
    }
}

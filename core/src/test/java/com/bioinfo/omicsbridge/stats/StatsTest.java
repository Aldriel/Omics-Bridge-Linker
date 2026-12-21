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

package com.bioinfo.omicsbridge.stats;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;

class StatsTest {

    @Test
    void upperTailMatchesAnExactCount() {
        // N = 20, K = 5, n = 4: P(X >= 2) = 1 - (1365 + 2275) / 4845.
        assertEquals(1205.0 / 4845, Hypergeometric.upperTail(2, 20, 5, 4), 1e-12);
        assertEquals(5.0 / 4845, Hypergeometric.upperTail(4, 20, 5, 4), 1e-12);
    }

    @Test
    void upperTailMatchesExactArithmeticOnLargePopulations() {
        assertEquals(1, ratio(10, 11420, 30, 40), 1e-9);
        assertEquals(1, ratio(3, 15000, 59, 120), 1e-9);
        assertEquals(1, ratio(1, 1000, 100, 50), 1e-9);
    }

    private static double ratio(int observed, int population, int successes, int drawn) {
        return exact(observed, population, successes, drawn)
                / Hypergeometric.upperTail(observed, population, successes, drawn);
    }

    /** Reference value with exact integers. */
    private static double exact(int observed, int population, int successes, int drawn) {
        BigInteger sum = BigInteger.ZERO;
        for (int i = observed; i <= Math.min(successes, drawn); i++) {
            sum = sum.add(choose(successes, i).multiply(choose(population - successes, drawn - i)));
        }
        return new BigDecimal(sum)
                .divide(new BigDecimal(choose(population, drawn)), MathContext.DECIMAL128)
                .doubleValue();
    }

    private static BigInteger choose(int n, int k) {
        BigInteger value = BigInteger.ONE;
        for (int i = 0; i < k; i++) {
            value = value.multiply(BigInteger.valueOf(n - i)).divide(BigInteger.valueOf(i + 1));
        }
        return value;
    }

    @Test
    void edgeCases() {
        assertEquals(1, Hypergeometric.upperTail(0, 10, 3, 3));
        assertEquals(0, Hypergeometric.upperTail(4, 10, 3, 3));
        assertEquals(1, Hypergeometric.upperTail(3, 10, 10, 3), 1e-12);
        assertEquals(0, Hypergeometric.upperTail(1, 0, 0, 0));
        assertEquals(0, Hypergeometric.logFactorial(1));
        assertEquals(Math.log(3628800), Hypergeometric.logFactorial(10), 1e-9);
        assertEquals(Math.log(10), Hypergeometric.logChoose(5, 2), 1e-12);
        assertTrue(Hypergeometric.logFactorial(200_000) > 0);
    }

    @Test
    void aGrownFactorialTableIsReused() throws Exception {
        Hypergeometric.logFactorial(32);
        Method grow = Hypergeometric.class.getDeclaredMethod("grow", int.class);
        grow.setAccessible(true);
        double[] table = (double[]) grow.invoke(null, 8);
        assertEquals(Hypergeometric.logFactorial(8), table[8], 0);
        assertTrue(table.length > 8);
    }

    @Test
    void inconsistentCountsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> Hypergeometric.upperTail(1, -1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> Hypergeometric.upperTail(1, 5, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> Hypergeometric.upperTail(1, 5, 1, -1));
        assertThrows(IllegalArgumentException.class, () -> Hypergeometric.upperTail(1, 5, 6, 1));
        assertThrows(IllegalArgumentException.class, () -> Hypergeometric.upperTail(1, 5, 1, 6));
        assertThrows(IllegalArgumentException.class, () -> Hypergeometric.upperTail(-1, 5, 1, 1));
    }

    @Test
    void benjaminiHochbergMatchesPAdjust() {
        // p.adjust(c(0.01, 0.04, 0.03, 0.2), "BH")
        assertArrayEquals(
                new double[] {0.04, 0.16 / 3, 0.16 / 3, 0.2},
                BenjaminiHochberg.adjust(new double[] {0.01, 0.04, 0.03, 0.2}),
                1e-12);
        assertArrayEquals(new double[] {1, 1}, BenjaminiHochberg.adjust(new double[] {1, 0.9}));
        assertArrayEquals(new double[0], BenjaminiHochberg.adjust(new double[0]));
    }
}

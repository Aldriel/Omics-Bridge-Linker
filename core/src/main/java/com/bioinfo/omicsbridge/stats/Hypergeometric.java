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

/**
 * Upper tail of the hypergeometric distribution, the one-sided Fisher exact test used by
 * over-representation analysis.
 *
 * <p>Out of {@code population} features, {@code successes} belong to the pathway; {@code drawn}
 * features are differential and {@code observed} of them fall in the pathway. The p-value is the
 * probability of seeing at least that many by chance. Terms are summed in log space so that
 * populations of tens of thousands do not overflow.
 */
public final class Hypergeometric {

    private static volatile double[] logFactorials = {0, 0};

    private Hypergeometric() {}

    /**
     * P(X &ge; observed).
     *
     * @param observed differential features in the pathway
     * @param population all features of the background
     * @param successes features of the pathway in the background
     * @param drawn differential features in the background
     * @return the p-value in [0, 1]; 1 when nothing is observed
     * @throws IllegalArgumentException when the counts are inconsistent
     */
    public static double upperTail(int observed, int population, int successes, int drawn) {
        if (population < 0
                || successes < 0
                || drawn < 0
                || successes > population
                || drawn > population
                || observed < 0) {
            throw new IllegalArgumentException("Inconsistent counts.");
        }
        if (observed == 0) {
            return 1;
        }
        int highest = Math.min(successes, drawn);
        int lowest = Math.max(observed, drawn - (population - successes));
        if (lowest > highest) {
            return 0;
        }
        double denominator = logChoose(population, drawn);
        double first = logTerm(lowest, population, successes, drawn) - denominator;
        double sum = 0;
        for (int i = lowest; i <= highest; i++) {
            sum += Math.exp(logTerm(i, population, successes, drawn) - denominator - first);
        }
        return Math.min(1, Math.exp(first) * sum);
    }

    private static double logTerm(int i, int population, int successes, int drawn) {
        return logChoose(successes, i) + logChoose(population - successes, drawn - i);
    }

    /** Natural log of the binomial coefficient. */
    static double logChoose(int n, int k) {
        return logFactorial(n) - logFactorial(k) - logFactorial(n - k);
    }

    /** Natural log of n!, from a table that grows when a larger n is asked for. */
    static double logFactorial(int n) {
        double[] table = logFactorials;
        if (n >= table.length) {
            table = grow(n);
        }
        return table[n];
    }

    private static synchronized double[] grow(int n) {
        double[] table = logFactorials;
        if (n < table.length) {
            return table;
        }
        double[] larger = java.util.Arrays.copyOf(table, Math.max(n + 1, table.length * 2));
        for (int i = table.length; i < larger.length; i++) {
            larger[i] = larger[i - 1] + Math.log(i);
        }
        logFactorials = larger;
        return larger;
    }
}

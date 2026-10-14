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

import java.util.Arrays;
import java.util.Comparator;

/**
 * Benjamini-Hochberg false discovery rate, the same values as R's {@code p.adjust(p, "BH")}.
 */
public final class BenjaminiHochberg {

    private BenjaminiHochberg() {}

    /**
     * Adjusts a family of p-values.
     *
     * @param p raw p-values, in any order
     * @return q-values in the same order
     */
    public static double[] adjust(double[] p) {
        int n = p.length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingDouble(i -> p[i]));
        double[] q = new double[n];
        double running = 1;
        for (int rank = n; rank >= 1; rank--) {
            int index = order[rank - 1];
            running = Math.min(running, p[index] * n / rank);
            q[index] = running;
        }
        return q;
    }
}

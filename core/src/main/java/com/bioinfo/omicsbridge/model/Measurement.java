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

/**
 * One row of an uploaded table, as typed by the laboratory.
 *
 * @param identifier gene or metabolite identifier, not yet resolved
 * @param log2FoldChange log2 of treated over control
 * @param adjustedP adjusted p-value (FDR); 0 when the table has no such column, 1 when the cell
 *     is NA
 */
public record Measurement(String identifier, double log2FoldChange, double adjustedP) {}

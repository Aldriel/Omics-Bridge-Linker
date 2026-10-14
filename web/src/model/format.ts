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

import type { Participant } from './types';

/** Names shown in a table cell before the list is cut. */
export const MAX_NAMES = 6;

/**
 * A number the server may send as "NaN" or "Infinity", read as a number.
 *
 * @param value number or Jackson's string for a non-finite double
 */
export function toNumber(value: number | string): number {
  return typeof value === 'number' ? value : Number(value);
}

/**
 * A p-value in scientific notation, blank when not finite.
 *
 * @param value the p-value
 */
export function scientific(value: number): string {
  return Number.isFinite(value) ? value.toExponential(2) : '';
}

/**
 * A log2 fold change with its sign.
 *
 * @param value the change
 */
export function signed(value: number): string {
  return `${value >= 0 ? '+' : ''}${value.toFixed(2)}`;
}

/**
 * Differential members over the pathway size, followed by the first names.
 *
 * @param names differential members
 * @param size members in Reactome
 * @returns for example "3/45 · HK2, LDHA, PKM"
 */
export function hits(names: string[], size: number): string {
  const count = `${names.length}/${size}`;
  if (names.length === 0) {
    return count;
  }
  const shown = names.slice(0, MAX_NAMES).join(', ');
  return `${count} · ${shown}${names.length > MAX_NAMES ? ', …' : ''}`;
}

/**
 * Participants with their fold change.
 *
 * @param list genes or metabolites of a reaction
 * @returns for example "LDHA (+2.80), PKM (+1.90)"
 */
export function participants(list: Participant[]): string {
  return list.map((p) => `${p.name} (${signed(p.log2FoldChange)})`).join(', ');
}

/**
 * Fill of a measured node: red when up, blue when down, stronger with a larger change. A
 * reaction or an unmeasured node is grey.
 *
 * @param log2FoldChange the change, or NaN
 */
export function color(log2FoldChange: number): string {
  if (!Number.isFinite(log2FoldChange) || log2FoldChange === 0) {
    return '#d7dbe0';
  }
  const strength = 0.25 + 0.6 * Math.min(1, Math.abs(log2FoldChange) / 4);
  const alpha = Math.round(strength * 100) / 100;
  return log2FoldChange > 0 ? `rgba(192, 57, 43, ${alpha})` : `rgba(44, 111, 187, ${alpha})`;
}

/**
 * Keeps a label inside its box.
 *
 * @param label full label
 * @param max longest label kept whole
 */
export function shorten(label: string, max = 30): string {
  return label.length <= max ? label : `${label.slice(0, max - 1)}…`;
}

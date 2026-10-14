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

import type { Lang } from '../model/preferences';
import type { Analysis, Workspace } from '../model/types';

/** Texts of one language. */
export interface Copy {
  title: string;
  intro: string;
  example: string;
  genes: string;
  metabolites: string;
  choose: string;
  noTable: string;
  maxP: string;
  minFold: string;
  hubLimit: string;
  measured: string;
  apply: string;
  exportPathways: string;
  exportCrossroads: string;
  report: string;
  titleField: string;
  guideButton: string;
  french: string;
  english: string;
  smaller: string;
  larger: string;
  empty: string;
  simulated: string;
  saved: string;
  working: string;
  guide: string[];
  tabPathways: string;
  tabCrossroads: string;
  tabNetwork: string;
  pathway: string;
  category: string;
  geneColumn: string;
  metaboliteColumn: string;
  jointP: string;
  q: string;
  reaction: string;
  agreement: string;
  score: string;
  related: string;
  networkCaption: string;
  columns: [string, string, string];
  noRows: string;
  agreements: Record<string, string>;
  statuses: Record<string, string>;
  summary: (analysis: Analysis) => string;
  unmapped: (count: number, list: string) => string;
  line: (line: number, message: string) => string;
  errors: Record<string, string>;
}

const ENGLISH: Copy = {
  title: 'Omics-Bridge Linker',
  intro:
    'Link your differential genes and metabolites through the human pathways and reactions of Reactome: joint enrichment, gene-metabolite crossroads and a network.',
  example: 'Open the simulated example (hypoxic tumour)',
  genes: 'Gene table',
  metabolites: 'Metabolite table',
  choose: 'Choose a file…',
  noTable: 'no table',
  maxP: 'Max adjusted p',
  minFold: 'Min |log2FC|',
  hubLimit: 'Crossroad hub limit',
  measured: 'Background: measured features only',
  apply: 'Apply',
  exportPathways: 'Export the pathways',
  exportCrossroads: 'Export the crossroads',
  report: 'Save the PDF',
  titleField: 'Report title',
  guideButton: 'User guide',
  french: 'French',
  english: 'English',
  smaller: 'Smaller text',
  larger: 'Larger text',
  empty: 'Open a gene table, a metabolite table, or the simulated example.',
  simulated: 'Simulated demonstration, not patient data.',
  saved: 'Saved.',
  working: 'Working…',
  guide: [
    'Tables: one row per gene or metabolite with an identifier, a log2 fold change and an adjusted p-value. DESeq2, edgeR, limma and MetaboAnalyst outputs are read as they are (tab, comma or semicolon). Genes: HGNC symbol, Ensembl or UniProt. Metabolites: ChEBI, HMDB, KEGG or common name.',
    'Enriched pathways: a joint hypergeometric test counts the differential genes and metabolites of each pathway; q is the Benjamini-Hochberg correction over every tested pathway. The background is the whole of Reactome, or only the measured features when the box is ticked.',
    'Crossroads: reactions where a differential enzyme meets a differential metabolite, with the direction agreement. Metabolites in more reactions than the hub limit (ATP, water, NAD+…) are left out. The network shows them in three columns: metabolites, reactions, genes; red is up, blue is down.',
    'Data: Reactome (CC BY 4.0), ChEBI (CC BY 4.0), HGNC (CC0). Your tables stay in memory for 30 minutes and are never written to disk.',
  ],
  tabPathways: 'Enriched pathways',
  tabCrossroads: 'Crossroads',
  tabNetwork: 'Network',
  pathway: 'Pathway',
  category: 'Category',
  geneColumn: 'Genes',
  metaboliteColumn: 'Metabolites',
  jointP: 'Joint p',
  q: 'q (BH)',
  reaction: 'Reaction',
  agreement: 'Agreement',
  score: 'Score',
  related: 'same participants',
  networkCaption: 'Crossroad network: metabolites, Reactome reactions and genes',
  columns: ['Metabolites', 'Reactions', 'Genes'],
  noRows: 'Nothing to show with these thresholds.',
  agreements: { SAME: 'Same direction', OPPOSITE: 'Opposite directions', MIXED: 'Mixed' },
  statuses: {
    NO_MAPPED: 'No identifier is known to Reactome.',
    NO_DIFFERENTIAL: 'No feature passes the thresholds.',
    NO_PATHWAY: 'No pathway contains the differential features.',
  },
  summary: (a) =>
    `Genes: ${a.genes.rows} rows, ${a.genes.mapped} recognised, ${a.genes.differential} differential. ` +
    `Metabolites: ${a.metabolites.rows} rows, ${a.metabolites.mapped} recognised, ${a.metabolites.differential} differential. ` +
    `${a.pathways.filter((p) => p.q <= 0.05).length} significant pathways (q ≤ 0.05), ${a.crossroads.length} crossroads.`,
  unmapped: (count, list) => `Identifiers unknown to Reactome (${count}): ${list}`,
  line: (line, message) => `Line ${line}: ${message}`,
  errors: {
    NO_TABLE: 'Open a table first.',
    NUMBER: 'Enter a number.',
    P_VALUE: 'The maximum adjusted p must be above 0 and at most 1.',
    FOLD_CHANGE: 'The minimum |log2FC| must be between 0 and 20.',
    HUB_LIMIT: 'The hub limit must be a whole number between 1 and 100000.',
    EMPTY: 'The table has no row.',
    TOO_MANY_ROWS: 'The table has more than 100,000 rows.',
    NO_FOLD_CHANGE: 'No log2 fold change column was found.',
    BAD_NUMBER: 'A value is not a number.',
    TOO_LARGE: 'The file is larger than 20 MB.',
    EXPIRED: 'The session expired after 30 minutes. Open the tables again.',
    NOT_FOUND: 'The session expired after 30 minutes. Open the tables again.',
    unknown: 'The request failed.',
  },
};

const FRENCH: Copy = {
  title: 'Omics-Bridge Linker',
  intro:
    'Reliez vos gènes et vos métabolites différentiels sur les voies et les réactions humaines de Reactome : enrichissement conjoint, carrefours gène-métabolite et réseau.',
  example: 'Ouvrir l’exemple simulé (tumeur hypoxique)',
  genes: 'Table de gènes',
  metabolites: 'Table de métabolites',
  choose: 'Choisir un fichier…',
  noTable: 'aucune table',
  maxP: 'p ajustée max',
  minFold: '|log2FC| min',
  hubLimit: 'Plafond des carrefours',
  measured: 'Fond : éléments mesurés seulement',
  apply: 'Appliquer',
  exportPathways: 'Exporter les voies',
  exportCrossroads: 'Exporter les carrefours',
  report: 'Enregistrer le PDF',
  titleField: 'Titre du rapport',
  guideButton: 'Guide d’utilisation',
  french: 'Français',
  english: 'Anglais',
  smaller: 'Texte plus petit',
  larger: 'Texte plus grand',
  empty: 'Ouvrez une table de gènes, une table de métabolites, ou l’exemple simulé.',
  simulated: 'Démonstration simulée, pas des données de patients.',
  saved: 'Enregistré.',
  working: 'Calcul en cours…',
  guide: [
    'Tables : une ligne par gène ou métabolite avec un identifiant, un log2 fold change et une p-value ajustée. Les sorties de DESeq2, edgeR, limma et MetaboAnalyst sont lues telles quelles (tabulation, virgule ou point-virgule). Gènes : symbole HGNC, Ensembl ou UniProt. Métabolites : ChEBI, HMDB, KEGG ou nom courant.',
    'Voies enrichies : un test hypergéométrique conjoint compte les gènes et les métabolites différentiels de chaque voie ; q est la correction de Benjamini-Hochberg sur toutes les voies testées. Le fond est Reactome entier, ou seulement les éléments mesurés si la case est cochée.',
    'Carrefours : réactions où une enzyme différentielle rencontre un métabolite différentiel, avec la concordance des sens. Les métabolites présents dans plus de réactions que le plafond (ATP, eau, NAD+…) sont ignorés. Le réseau les montre en trois colonnes : métabolites, réactions, gènes ; rouge pour une hausse, bleu pour une baisse.',
    'Données : Reactome (CC BY 4.0), ChEBI (CC BY 4.0), HGNC (CC0). Vos tables restent en mémoire 30 minutes et ne sont jamais écrites sur disque.',
  ],
  tabPathways: 'Voies enrichies',
  tabCrossroads: 'Carrefours',
  tabNetwork: 'Réseau',
  pathway: 'Voie',
  category: 'Catégorie',
  geneColumn: 'Gènes',
  metaboliteColumn: 'Métabolites',
  jointP: 'p conjointe',
  q: 'q (BH)',
  reaction: 'Réaction',
  agreement: 'Concordance',
  score: 'Score',
  related: 'mêmes participants',
  networkCaption: 'Réseau des carrefours : métabolites, réactions Reactome et gènes',
  columns: ['Métabolites', 'Réactions', 'Gènes'],
  noRows: 'Rien à afficher avec ces seuils.',
  agreements: { SAME: 'Même sens', OPPOSITE: 'Sens opposés', MIXED: 'Mixte' },
  statuses: {
    NO_MAPPED: 'Aucun identifiant n’est connu de Reactome.',
    NO_DIFFERENTIAL: 'Aucun élément ne passe les seuils.',
    NO_PATHWAY: 'Aucune voie ne contient les éléments différentiels.',
  },
  summary: (a) =>
    `Gènes : ${a.genes.rows} lignes, ${a.genes.mapped} reconnus, ${a.genes.differential} différentiels. ` +
    `Métabolites : ${a.metabolites.rows} lignes, ${a.metabolites.mapped} reconnus, ${a.metabolites.differential} différentiels. ` +
    `${a.pathways.filter((p) => p.q <= 0.05).length} voies significatives (q ≤ 0,05), ${a.crossroads.length} carrefours.`,
  unmapped: (count, list) => `Identifiants inconnus de Reactome (${count}) : ${list}`,
  line: (line, message) => `Ligne ${line} : ${message}`,
  errors: {
    NO_TABLE: 'Ouvrez d’abord une table.',
    NUMBER: 'Entrez un nombre.',
    P_VALUE: 'La p ajustée maximale doit être supérieure à 0 et d’au plus 1.',
    FOLD_CHANGE: 'Le |log2FC| minimal doit être compris entre 0 et 20.',
    HUB_LIMIT: 'Le plafond des carrefours doit être un entier entre 1 et 100000.',
    EMPTY: 'La table ne contient aucune ligne.',
    TOO_MANY_ROWS: 'La table dépasse 100 000 lignes.',
    NO_FOLD_CHANGE: 'Aucune colonne de log2 fold change n’a été trouvée.',
    BAD_NUMBER: 'Une valeur n’est pas un nombre.',
    TOO_LARGE: 'Le fichier dépasse 20 Mo.',
    EXPIRED: 'La session a expiré après 30 minutes. Ouvrez de nouveau les tables.',
    NOT_FOUND: 'La session a expiré après 30 minutes. Ouvrez de nouveau les tables.',
    unknown: 'La requête a échoué.',
  },
};

/** Texts of a language. */
export function texts(language: Lang): Copy {
  return language === 'fr' ? FRENCH : ENGLISH;
}

/**
 * Summary line for an open workspace: counts, the outcome and the simulated warning.
 *
 * @param text current language
 * @param workspace the open workspace
 */
export function describe(text: Copy, workspace: Workspace): string {
  const analysis = workspace.analysis;
  if (!analysis) {
    return text.empty;
  }
  const parts = [text.summary(analysis)];
  if (analysis.status !== 'OK') {
    parts.push(text.statuses[analysis.status]);
  }
  if (workspace.simulated) {
    parts.push(text.simulated);
  }
  return parts.join(' ');
}

/**
 * Identifiers Reactome does not know, both layers together, or blank.
 *
 * @param text current language
 * @param analysis the result
 */
export function unmappedText(text: Copy, analysis: Analysis): string {
  const count = analysis.genes.unmappedCount + analysis.metabolites.unmappedCount;
  if (count === 0) {
    return '';
  }
  const shown = [...analysis.genes.unmapped, ...analysis.metabolites.unmapped];
  const list = shown.join(', ') + (count > shown.length ? ', …' : '');
  return text.unmapped(count, list);
}

/**
 * Sentence for an error code, with the line of a table error.
 *
 * @param text current language
 * @param code stable code
 * @param line 1-based line, or 0
 */
export function errorText(text: Copy, code: string, line = 0): string {
  const message = text.errors[code] ?? text.errors.unknown;
  return line > 0 ? text.line(line, message) : message;
}

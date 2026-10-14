/** The two layers of a study, as named in the upload routes. */
export type Layer = 'genes' | 'metabolites';

/** Settings the visitor can change. */
export interface AnalysisSettings {
  maxAdjustedP: number;
  minAbsLog2FoldChange: number;
  /** REACTOME: every Reactome entity; MEASURED: only the rows of the tables. */
  background: 'REACTOME' | 'MEASURED';
  hubLimit: number;
}

/** What happened to the rows of one table. */
export interface LayerSummary {
  file: string;
  rows: number;
  mapped: number;
  differential: number;
  /** First unrecognised identifiers, at most 30. */
  unmapped: string[];
  unmappedCount: number;
}

/** One pathway with at least one differential member. */
export interface PathwayResult {
  id: string;
  name: string;
  category: string;
  geneSize: number;
  metaboliteSize: number;
  geneHits: string[];
  metaboliteHits: string[];
  up: number;
  down: number;
  geneP: number;
  metaboliteP: number;
  p: number;
  q: number;
}

/** A gene or a metabolite taking part in a crossroad. */
export interface Participant {
  id: string;
  name: string;
  log2FoldChange: number;
  adjustedP: number;
}

/** A reaction where a differential enzyme meets a differential metabolite. */
export interface Crossroad {
  reactionId: string;
  name: string;
  genes: Participant[];
  metabolites: Participant[];
  agreement: 'SAME' | 'OPPOSITE' | 'MIXED';
  score: number;
  /** Other reactions with exactly the same participants. */
  related: string[];
}

/** A node of the three-column network. */
export interface NetworkNode {
  id: string;
  label: string;
  kind: 'METABOLITE' | 'REACTION' | 'GENE';
  row: number;
  /** NaN for a reaction, serialised by Jackson as the string "NaN". */
  log2FoldChange: number | string;
}

/** The crossroads drawn as metabolites, reactions and genes. */
export interface Network {
  nodes: NetworkNode[];
  edges: { reaction: string; participant: string }[];
}

/** Result of the integration. */
export interface Analysis {
  simulated: boolean;
  status: 'OK' | 'NO_MAPPED' | 'NO_DIFFERENTIAL' | 'NO_PATHWAY';
  settings: AnalysisSettings;
  genes: LayerSummary;
  metabolites: LayerSummary;
  pathways: PathwayResult[];
  crossroads: Crossroad[];
  network: Network;
}

/** A visitor's workspace. */
export interface Workspace {
  id: string;
  genesFile: string;
  metabolitesFile: string;
  simulated: boolean;
  settings: AnalysisSettings;
  /** Null until a table is open. */
  analysis: Analysis | null;
}

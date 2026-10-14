import type { Analysis, Workspace } from '../model/types';

/** A small integration shaped like the server answer for the simulated tumour. */
export const analysis: Analysis = {
  simulated: true,
  status: 'OK',
  settings: { maxAdjustedP: 0.05, minAbsLog2FoldChange: 1, background: 'REACTOME', hubLimit: 150 },
  genes: {
    file: 'warburg_genes_DESeq2.tsv',
    rows: 900,
    mapped: 897,
    differential: 23,
    unmapped: ['LOC105379', 'novel_transcript_7'],
    unmappedCount: 2,
  },
  metabolites: {
    file: 'warburg_metabolites.csv',
    rows: 40,
    mapped: 39,
    differential: 13,
    unmapped: ['Unknown m/z 245.0921'],
    unmappedCount: 3,
  },
  pathways: [
    {
      id: 'R-HSA-70171',
      name: 'Glycolysis',
      category: 'Metabolism',
      geneSize: 72,
      metaboliteSize: 30,
      geneHits: ['HK2', 'PFKP', 'ALDOA', 'GAPDH', 'PGK1', 'ENO1', 'PKM'],
      metaboliteHits: ['lactate'],
      up: 8,
      down: 0,
      geneP: 1e-9,
      metaboliteP: 0.01,
      p: 1.2e-12,
      q: 3.4e-10,
    },
    {
      id: 'R-HSA-0',
      name: 'Odd pathway',
      category: 'Other',
      geneSize: 10,
      metaboliteSize: 0,
      geneHits: [],
      metaboliteHits: ['citrate'],
      up: 0,
      down: 1,
      geneP: 1,
      metaboliteP: 0.2,
      p: 0.2,
      q: 0.6,
    },
  ],
  crossroads: [
    {
      reactionId: 'R-HSA-70510',
      name: 'LDHA tetramer reduces pyruvate to lactate',
      genes: [{ id: 'LDHA', name: 'LDHA', log2FoldChange: 2.8, adjustedP: 1e-8 }],
      metabolites: [
        { id: 'CHEBI:422', name: 'lactate', log2FoldChange: 2.1, adjustedP: 1e-4 },
        { id: 'CHEBI:15361', name: 'pyruvate', log2FoldChange: -0.5, adjustedP: 0.03 },
      ],
      agreement: 'MIXED',
      score: 7.25,
      related: ['R-HSA-71849'],
    },
    {
      reactionId: 'R-HSA-1',
      name: 'Another reaction',
      genes: [{ id: 'SDHB', name: 'SDHB', log2FoldChange: -1.2, adjustedP: 0.001 }],
      metabolites: [{ id: 'CHEBI:30031', name: 'succinate', log2FoldChange: 1.5, adjustedP: 0.01 }],
      agreement: 'OPPOSITE',
      score: 3,
      related: [],
    },
  ],
  network: {
    nodes: [
      { id: 'CHEBI:422', label: 'lactate', kind: 'METABOLITE', row: 0, log2FoldChange: 2.1 },
      { id: 'CHEBI:15361', label: 'pyruvate', kind: 'METABOLITE', row: 1, log2FoldChange: -0.5 },
      {
        id: 'R-HSA-70510',
        label: 'LDHA tetramer reduces pyruvate to lactate',
        kind: 'REACTION',
        row: 0,
        log2FoldChange: 'NaN',
      },
      { id: 'LDHA', label: 'LDHA', kind: 'GENE', row: 0, log2FoldChange: 2.8 },
    ],
    edges: [
      { reaction: 'R-HSA-70510', participant: 'CHEBI:422' },
      { reaction: 'R-HSA-70510', participant: 'CHEBI:15361' },
      { reaction: 'R-HSA-70510', participant: 'LDHA' },
      { reaction: 'R-HSA-70510', participant: 'missing' },
    ],
  },
};

/** The workspace returned when the example is opened. */
export const workspace: Workspace = {
  id: 'w1',
  genesFile: 'warburg_genes_DESeq2.tsv',
  metabolitesFile: 'warburg_metabolites.csv',
  simulated: true,
  settings: analysis.settings,
  analysis,
};

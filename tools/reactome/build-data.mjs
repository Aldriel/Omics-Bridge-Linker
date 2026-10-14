// Builds the human Reactome resources shipped in the core module.
//
// Usage: node tools/reactome/build-data.mjs <download folder>
//
// The folder must hold the files listed in tools/reactome/README.md: the Reactome exports
// (CC BY 4.0), the HGNC complete set (CC0) and the ChEBI flat files (CC BY 4.0). The script keeps
// Homo sapiens only and writes five gzip tables plus a sources file next to the Java code that
// reads them.

import { createReadStream, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { createInterface } from 'node:readline';
import { dirname, isAbsolute, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { gunzipSync, gzipSync } from 'node:zlib';

const SOURCE = process.argv[2];
if (!SOURCE) {
  console.error('Usage: node tools/reactome/build-data.mjs <download folder>');
  process.exit(1);
}
const HUMAN = 'Homo sapiens';
const HERE = dirname(fileURLToPath(import.meta.url));
const OUT = join(HERE, '../../core/src/main/resources/com/bioinfo/omicsbridge/reactome');
const REACTOME_RELEASE = process.env.REACTOME_RELEASE ?? '97';

/** Calls back once per tab-separated line of a plain or gzip file. */
async function eachRow(name, callback) {
  const path = isAbsolute(name) ? name : join(SOURCE, name);
  const lines = name.endsWith('.gz')
    ? gunzipSync(readFileSync(path)).toString('utf8').split('\n')
    : createInterface({ input: createReadStream(path), crlfDelay: Infinity });
  for await (const line of lines) {
    if (line.length > 0) {
      callback(line.split('\t'));
    }
  }
}

/** UniProt accession without the isoform suffix: O00159-3 becomes O00159. */
const baseAccession = (id) => id.replace(/-\d+$/, '');

/** Lower-case name without HTML tags or repeated spaces, used as a lookup key. */
const nameKey = (name) =>
  name
    .replace(/<[^>]+>/g, '')
    .replace(/\s+/g, ' ')
    .trim()
    .toLowerCase();

/** Reactome entity name without the compartment: "LACT [cytosol]" becomes "LACT". */
const withoutCompartment = (name) => name.replace(/\s*\[[^\]]*\]\s*$/, '');

/**
 * Lookup table that keeps, for each key, the target of best (lowest) priority. Two different
 * targets at the same priority make the key ambiguous, and an ambiguous key is dropped.
 */
class KeyTable {
  constructor() {
    this.best = new Map();
  }

  offer(key, target, priority) {
    if (!key) {
      return;
    }
    const current = this.best.get(key);
    if (!current || priority < current.priority) {
      this.best.set(key, { target, priority, ambiguous: false });
    } else if (priority === current.priority && target !== current.target) {
      current.ambiguous = true;
    }
  }

  rows() {
    return [...this.best.entries()]
      .filter(([, value]) => !value.ambiguous)
      .map(([key, value]) => [key, value.target])
      .sort((a, b) => (a[0] < b[0] ? -1 : a[0] > b[0] ? 1 : 0));
  }
}

function writeTable(name, header, rows) {
  const text = [header.join('\t'), ...rows.map((row) => row.join('\t'))].join('\n') + '\n';
  writeFileSync(join(OUT, name), gzipSync(Buffer.from(text, 'utf8'), { level: 9 }));
  console.log(`${name}: ${rows.length} rows`);
}

// ---------------------------------------------------------------- HGNC genes
// One gene is one approved HGNC symbol. Reactome speaks UniProt, so the symbol is found through
// the uniprot_ids column of HGNC.
const hgncRows = [];
let hgncHeader = null;
await eachRow('hgnc.txt', (cells) => {
  if (!hgncHeader) {
    hgncHeader = cells;
    return;
  }
  const row = Object.fromEntries(hgncHeader.map((column, i) => [column, cells[i] ?? '']));
  if (row.status === 'Approved') {
    hgncRows.push(row);
  }
});
const list = (value) =>
  value
    .replace(/"/g, '')
    .split('|')
    .map((item) => item.trim())
    .filter(Boolean);
const symbolOfUniProt = new Map();
for (const row of hgncRows) {
  for (const accession of list(row.uniprot_ids)) {
    if (!symbolOfUniProt.has(accession)) {
      symbolOfUniProt.set(accession, row.symbol);
    }
  }
}

// ------------------------------------------------------------ Reactome tree
const pathwayName = new Map();
await eachRow('ReactomePathways.txt', ([id, name, species]) => {
  if (species === HUMAN) {
    pathwayName.set(id, name);
  }
});
const parents = new Map();
await eachRow('ReactomePathwaysRelation.txt', ([parent, child]) => {
  if (pathwayName.has(parent) && pathwayName.has(child)) {
    if (!parents.has(child)) {
      parents.set(child, []);
    }
    parents.get(child).push(parent);
  }
});
/** Top-level ancestor ("Metabolism", "Signal Transduction"…). Ties keep the first by name. */
function topLevel(id) {
  const tops = new Set();
  const stack = [id];
  const seen = new Set();
  while (stack.length > 0) {
    const current = stack.pop();
    if (seen.has(current)) {
      continue;
    }
    seen.add(current);
    const up = parents.get(current) ?? [];
    if (up.length === 0) {
      tops.add(pathwayName.get(current));
    }
    stack.push(...up);
  }
  return [...tops].sort()[0];
}

// --------------------------------------------- pathway and reaction members
const pathwayGenes = new Map();
const pathwayChebi = new Map();
const add = (map, key, value) => {
  if (!map.has(key)) {
    map.set(key, new Set());
  }
  map.get(key).add(value);
};
let unknownProteins = 0;
await eachRow('UniProt2Reactome.txt', ([accession, pathway, , , , species]) => {
  if (species !== HUMAN || !pathwayName.has(pathway)) {
    return;
  }
  const symbol = symbolOfUniProt.get(baseAccession(accession));
  if (symbol) {
    add(pathwayGenes, pathway, symbol);
  } else {
    unknownProteins++;
  }
});
await eachRow('ChEBI2Reactome.txt', ([chebi, pathway, , , , species]) => {
  if (species === HUMAN && pathwayName.has(pathway)) {
    add(pathwayChebi, pathway, Number(chebi));
  }
});

const reactionName = new Map();
const reactionGenes = new Map();
const reactionChebi = new Map();
const reactomeChebiNames = new Map();
await eachRow('UniProt2Reactome_PE_Reactions.txt', ([accession, , , reaction, , name, , species]) => {
  if (species !== HUMAN) {
    return;
  }
  const symbol = symbolOfUniProt.get(baseAccession(accession));
  if (symbol) {
    reactionName.set(reaction, name);
    add(reactionGenes, reaction, symbol);
  }
});
await eachRow('ChEBI2Reactome_PE_Reactions.txt', ([chebi, , entity, reaction, , name, , species]) => {
  if (species !== HUMAN) {
    return;
  }
  reactionName.set(reaction, name);
  add(reactionChebi, reaction, Number(chebi));
  add(reactomeChebiNames, Number(chebi), withoutCompartment(entity));
});

const reactomeChebi = new Set();
for (const members of [...pathwayChebi.values(), ...reactionChebi.values()]) {
  for (const chebi of members) {
    reactomeChebi.add(chebi);
  }
}
const reactomeGenes = new Set();
for (const members of [...pathwayGenes.values(), ...reactionGenes.values()]) {
  for (const symbol of members) {
    reactomeGenes.add(symbol);
  }
}

// ------------------------------------------------------------ gene keys
// Priority: approved symbol, Ensembl and UniProt (0), previous symbols (1), aliases (2).
const geneKeys = new KeyTable();
for (const row of hgncRows) {
  if (!reactomeGenes.has(row.symbol)) {
    continue;
  }
  geneKeys.offer(row.symbol.toUpperCase(), row.symbol, 0);
  geneKeys.offer(row.ensembl_gene_id.toUpperCase(), row.symbol, 0);
  for (const accession of list(row.uniprot_ids)) {
    geneKeys.offer(accession.toUpperCase(), row.symbol, 0);
  }
  for (const previous of list(row.prev_symbol)) {
    geneKeys.offer(previous.toUpperCase(), row.symbol, 1);
  }
  for (const alias of list(row.alias_symbol)) {
    geneKeys.offer(alias.toUpperCase(), row.symbol, 2);
  }
}

// ------------------------------------------------------------ ChEBI
// A secondary ChEBI id points to its primary entry. Conjugate acids, bases and tautomers are the
// same metabolite at another protonation: the lab measures L-lactic acid, Reactome draws
// L-lactate in one reaction and L-lactic acid in another. All the forms of one metabolite are
// merged into a group, represented by the form Reactome uses most.
const primaryOf = new Map();
const compoundName = new Map();
await eachRow('chebi_compounds.tsv.gz', ([id, name, , , parent, , , , ascii]) => {
  if (id === 'id') {
    return;
  }
  const number = Number(id);
  primaryOf.set(number, parent ? Number(parent) : number);
  compoundName.set(number, (ascii || name).trim());
});
const primary = (id) => primaryOf.get(id) ?? id;
const SAME_SPECIES = new Set(['6', '7', '11']);
const root = new Map();
/** Union-find root of a ChEBI entry. */
function find(id) {
  let current = id;
  while (root.has(current) && root.get(current) !== current) {
    current = root.get(current);
  }
  root.set(id, current);
  return current;
}
await eachRow('chebi_relation.tsv.gz', ([, type, from, to]) => {
  if (SAME_SPECIES.has(type)) {
    const a = find(primary(Number(from)));
    const b = find(primary(Number(to)));
    if (a !== b) {
      root.set(a, b);
    }
  }
});

const rawDegree = new Map();
for (const [, members] of reactionChebi) {
  for (const chebi of members) {
    rawDegree.set(chebi, (rawDegree.get(chebi) ?? 0) + 1);
  }
}
/** Representative of each group that holds a Reactome entry: the form used most by Reactome. */
const representative = new Map();
const groupSize = new Map();
for (const chebi of reactomeChebi) {
  const group = find(primary(chebi));
  groupSize.set(group, (groupSize.get(group) ?? 0) + 1);
  const current = representative.get(group);
  const better =
    current === undefined ||
    (rawDegree.get(chebi) ?? 0) > (rawDegree.get(current) ?? 0) ||
    ((rawDegree.get(chebi) ?? 0) === (rawDegree.get(current) ?? 0) && chebi < current);
  if (better) {
    representative.set(group, chebi);
  }
}
const groupOf = (chebi) => representative.get(find(primary(chebi)));
console.log(`Largest protonation group: ${Math.max(...groupSize.values())} Reactome entries`);

/** Reactome group reached from a ChEBI entry, with 0 for a form Reactome uses, or null. */
function toReactome(id) {
  const group = groupOf(id);
  if (group === undefined) {
    return null;
  }
  return { chebi: group, depth: reactomeChebi.has(primary(id)) ? 0 : 1 };
}
for (const map of [pathwayChebi, reactionChebi]) {
  for (const [key, members] of map) {
    map.set(key, new Set([...members].map(groupOf)));
  }
}
const groupNames = new Map();
for (const [chebi, names] of reactomeChebiNames) {
  for (const name of names) {
    add(groupNames, groupOf(chebi), name);
  }
}
const groups = new Set(representative.values());

// Priority of a metabolite key: the depth of the protonation walk, so a direct entry beats a
// conjugate. Names add 3 for synonyms so a main name always wins over a synonym.
const metaboliteKeys = new KeyTable();
for (const id of primaryOf.keys()) {
  const hit = toReactome(id);
  if (hit) {
    metaboliteKeys.offer(`CHEBI:${id}`, hit.chebi, hit.depth);
    metaboliteKeys.offer(nameKey(compoundName.get(id) ?? ''), hit.chebi, hit.depth);
  }
}
let hmdbKeys = 0;
let keggKeys = 0;
await eachRow('chebi_database_accession.tsv.gz', ([, compound, accession, type, , source]) => {
  if (type !== 'MANUAL_X_REF') {
    return;
  }
  const hit = toReactome(Number(compound));
  if (!hit) {
    return;
  }
  if (source === '35' && /^HMDB\d+$/i.test(accession)) {
    const digits = accession.slice(4).padStart(7, '0');
    metaboliteKeys.offer(`HMDB${digits}`, hit.chebi, hit.depth);
    hmdbKeys++;
  } else if (source === '45' && /^C\d{5}$/.test(accession)) {
    metaboliteKeys.offer(accession, hit.chebi, hit.depth);
    keggKeys++;
  }
});
await eachRow('chebi_names.tsv.gz', ([, compound, name, , , , language, ascii]) => {
  if (language !== 'en') {
    return;
  }
  const hit = toReactome(Number(compound));
  if (hit) {
    metaboliteKeys.offer(nameKey(ascii || name), hit.chebi, hit.depth + 3);
  }
});
for (const [chebi, names] of groupNames) {
  for (const name of names) {
    metaboliteKeys.offer(nameKey(name), chebi, 3);
  }
}
// Names a laboratory types that ChEBI keeps for a generic or racemic entry ("lactate",
// "glucose"). The curated list maps them to the form found in human metabolism.
let curated = 0;
await eachRow(join(HERE, 'common-names.tsv'), ([name, chebi]) => {
  if (name.startsWith('#') || !chebi) {
    return;
  }
  const hit = toReactome(Number(chebi.replace('CHEBI:', '')));
  if (!hit) {
    throw new Error(`Curated name ${name} points to ${chebi}, which is not in Reactome.`);
  }
  metaboliteKeys.offer(nameKey(name), hit.chebi, -1);
  curated++;
});
console.log(`Curated names: ${curated}`);

// ------------------------------------------------------------ output
mkdirSync(OUT, { recursive: true });
const sortedIds = (map) => [...map.keys()].sort();
const pathwayRows = sortedIds(pathwayName)
  .filter((id) => pathwayGenes.has(id) || pathwayChebi.has(id))
  .map((id) => [
    id,
    pathwayName.get(id),
    topLevel(id) ?? '',
    [...(pathwayGenes.get(id) ?? [])].sort().join(','),
    [...(pathwayChebi.get(id) ?? [])].sort((a, b) => a - b).join(','),
  ]);
writeTable('pathways.tsv.gz', ['id', 'name', 'category', 'genes', 'chebi'], pathwayRows);

const reactionRows = sortedIds(reactionName)
  .filter((id) => reactionGenes.has(id) && reactionChebi.has(id))
  .map((id) => [
    id,
    reactionName.get(id).replace(/\t/g, ' '),
    [...reactionGenes.get(id)].sort().join(','),
    [...reactionChebi.get(id)].sort((a, b) => a - b).join(','),
  ]);
writeTable('reactions.tsv.gz', ['id', 'name', 'genes', 'chebi'], reactionRows);

const degree = new Map();
for (const [, members] of reactionChebi) {
  for (const chebi of members) {
    degree.set(chebi, (degree.get(chebi) ?? 0) + 1);
  }
}
/** ChEBI name without the charge state: "succinate(2-)" and "L-alanine zwitterion" read better
 * as "succinate" and "L-alanine", and the protonation forms are merged anyway. */
const displayName = (name) =>
  name
    .replace(/\s+zwitterion$/, '')
    .replace(/\(\d*[+-]\)$/, '')
    .trim();
const compoundRows = [...groups]
  .sort((a, b) => a - b)
  .map((chebi) => [
    chebi,
    displayName(compoundName.get(chebi) ?? [...(groupNames.get(chebi) ?? ['?'])][0]),
    degree.get(chebi) ?? 0,
  ]);
writeTable('compounds.tsv.gz', ['chebi', 'name', 'reactions'], compoundRows);
writeTable('genes.tsv.gz', ['key', 'symbol'], geneKeys.rows());
writeTable('metabolites.tsv.gz', ['key', 'chebi'], metaboliteKeys.rows());

writeFileSync(
  join(OUT, 'SOURCES.txt'),
  [
    `Reactome release ${REACTOME_RELEASE}, Homo sapiens (https://reactome.org), CC BY 4.0.`,
    'Milacic M. et al. The Reactome Pathway Knowledgebase 2024. Nucleic Acids Res. 2024.',
    'ChEBI flat files (https://www.ebi.ac.uk/chebi), CC BY 4.0: names, HMDB and KEGG',
    'cross-references, conjugate acid/base and tautomer relations.',
    'HGNC complete set (https://www.genenames.org), CC0: symbols, aliases, Ensembl, UniProt.',
    'Built by tools/reactome/build-data.mjs. Only Homo sapiens entries are kept.',
    '',
  ].join('\n'),
);

const top = [...degree.entries()].sort((a, b) => b[1] - a[1]).slice(0, 40);
console.log(`HMDB keys ${hmdbKeys}, KEGG keys ${keggKeys}, proteins without HGNC ${unknownProteins}`);
console.log(`Reactome genes ${reactomeGenes.size}, ChEBI ${reactomeChebi.size}, groups ${groups.size}`);
console.log('Busiest metabolites:', top.map(([c, n]) => `${compoundName.get(c)}=${n}`).join('; '));

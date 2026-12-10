/*
 * Copyright 2026 Metabolix - Consultant en Bioinformatique/Biocomputing Consultant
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

import { readFile } from 'node:fs/promises';
import { expect, test, type Page } from '@playwright/test';

/** The visible words of one language, so each journey runs in French and in English. */
function words(locale: string | undefined) {
  const french = (locale ?? '').toLowerCase().startsWith('fr');
  return french
    ? {
        example: 'Ouvrir l’exemple simulé (tumeur hypoxique)',
        guide: 'Guide d’utilisation',
        larger: 'Texte plus grand',
        pdf: 'Enregistrer le PDF',
        pathways: 'Exporter les voies',
        crossroadsTab: 'Carrefours',
        networkTab: 'Réseau',
        apply: 'Appliquer',
        genes: 'Table de gènes',
        metabolites: 'Table de métabolites',
        maxP: 'p ajustée max',
        other: 'Anglais',
        otherExample: 'Open the simulated example (hypoxic tumour)',
        simulated: /pas des données de patients/,
        badP: 'La p ajustée maximale doit être supérieure à 0 et d’au plus 1.',
        badLine: 'Ligne 3 : Une valeur n’est pas un nombre.',
        saved: 'Enregistré.',
        network: /Réseau des carrefours/,
      }
    : {
        example: 'Open the simulated example (hypoxic tumour)',
        guide: 'User guide',
        larger: 'Larger text',
        pdf: 'Save the PDF',
        pathways: 'Export the pathways',
        crossroadsTab: 'Crossroads',
        networkTab: 'Network',
        apply: 'Apply',
        genes: 'Gene table',
        metabolites: 'Metabolite table',
        maxP: 'Max adjusted p',
        other: 'French',
        otherExample: 'Ouvrir l’exemple simulé (tumeur hypoxique)',
        simulated: /not patient data/,
        badP: 'The maximum adjusted p must be above 0 and at most 1.',
        badLine: 'Line 3: A value is not a number.',
        saved: 'Saved.',
        network: /Crossroad network/,
      };
}

async function openExample(page: Page, example: string) {
  await page.goto('/');
  await page.getByRole('button', { name: example }).click();
  await expect(page.getByRole('link', { name: 'Glycolysis' }).first()).toBeVisible();
}

/** A small DESeq2 result: glycolytic enzymes up, a respiratory subunit down. */
const GENES = [
  '\tbaseMean\tlog2FoldChange\tlfcSE\tstat\tpvalue\tpadj',
  'HK2\t900\t2.4\t0.2\t12\t1e-30\t1e-28',
  'LDHA\t5000\t2.8\t0.2\t14\t1e-40\t1e-38',
  'PKM\t4000\t1.6\t0.2\t8\t1e-12\t1e-10',
  'SLC16A3\t700\t2.2\t0.3\t7\t1e-10\t1e-8',
  'SDHB\t1200\t-1.3\t0.2\t-6\t1e-8\t1e-6',
  'ACTB\t9000\t0.05\t0.1\t0.5\t0.6\t0.8',
].join('\n');

/** A MetaboAnalyst-like result with names and HMDB accessions. */
const METABOLITES = [
  'Compound,log2(FC),raw.pval,FDR',
  'lactate,2.1,1e-6,1e-4',
  'HMDB0000243,1.4,1e-4,0.002',
  'succinate,1.2,1e-3,0.01',
  'citrate,-0.2,0.5,0.7',
].join('\n');

test('the simulated tumour can be linked and reported', async ({ page, locale }) => {
  const w = words(locale);
  await openExample(page, w.example);
  await expect(page.getByRole('status')).toHaveText(w.simulated);
  await expect(page.getByText('LOC105379', { exact: false })).toBeVisible();
  await page.getByRole('button', { name: w.guide }).click();
  await expect(page.getByText(/CC BY 4\.0/)).toBeVisible();
  await page.getByRole('button', { name: w.larger }).click();
  const download = page.waitForEvent('download');
  await page.getByRole('button', { name: w.pdf }).click();
  expect((await download).suggestedFilename()).toBe('Omics-Bridge.pdf');
  await expect(page.getByRole('link', { name: /Metabolix/ })).toBeVisible();
  await expect(page.getByRole('link', { name: 'support@metabolix.ca' })).toBeVisible();
  await expect(page.getByRole('link', { name: /Ko-fi/ })).toHaveCount(0);
  await expect(page.getByRole('link', { name: 'contact@maximeethier.com' })).toHaveCount(0);
});

test('lactate dehydrogenase is the first crossroad and appears in the network', async ({
  page,
  locale,
}) => {
  const w = words(locale);
  await openExample(page, w.example);
  await page.getByRole('tab', { name: w.crossroadsTab }).click();
  const first = page.locator('tbody tr').first();
  await expect(first.getByRole('link')).toHaveAttribute('href', /R-HSA-70510$/);
  await expect(first).toContainText('LDHA (+');
  await page.getByRole('tab', { name: w.networkTab }).click();
  const network = page.getByRole('img', { name: w.network });
  await expect(network).toBeVisible();
  await expect(network.getByText('LDHA', { exact: true })).toBeVisible();
});

test('the pathway table downloads as tab-separated text', async ({ page, locale }) => {
  const w = words(locale);
  await openExample(page, w.example);
  const download = page.waitForEvent('download');
  await page.getByRole('button', { name: w.pathways }).click();
  const file = await download;
  expect(file.suggestedFilename()).toBe('Omics-Bridge-pathways.tsv');
  const text = await readFile(await file.path(), 'utf8');
  expect(text.startsWith('pathway_id\tpathway\t')).toBe(true);
  expect(text).toContain('Glycolysis');
  await expect(page.getByRole('status')).toHaveText(w.saved);
});

test('a p-value threshold out of range is refused before any request', async ({ page, locale }) => {
  const w = words(locale);
  await openExample(page, w.example);
  await page.getByLabel(w.maxP).fill('1.5');
  await page.getByRole('button', { name: w.apply }).click();
  await expect(page.getByRole('status')).toHaveText(w.badP);
});

test('a visitor links her own DESeq2 and MetaboAnalyst tables', async ({ page, locale }) => {
  const w = words(locale);
  await page.goto('/');
  await page.getByLabel(w.genes).setInputFiles({
    name: 'tumour_vs_normal.tsv',
    mimeType: 'text/tab-separated-values',
    buffer: Buffer.from(GENES),
  });
  await expect(page.getByText('tumour_vs_normal.tsv')).toBeVisible();
  await page.getByLabel(w.metabolites).setInputFiles({
    name: 'plasma.csv',
    mimeType: 'text/csv',
    buffer: Buffer.from(METABOLITES),
  });
  await expect(page.getByText('plasma.csv')).toBeVisible();
  await expect(page.getByRole('status')).not.toHaveText(w.simulated);
  await page.getByRole('tab', { name: w.crossroadsTab }).click();
  await expect(page.locator('tbody')).toContainText('LDHA (+2.80)');
  await expect(page.locator('tbody')).toContainText('SDHB (-1.30)');
});

test('a table with a broken value names the line', async ({ page, locale }) => {
  const w = words(locale);
  await page.goto('/');
  await page.getByLabel(w.metabolites).setInputFiles({
    name: 'broken.csv',
    mimeType: 'text/csv',
    buffer: Buffer.from('id,log2FC,padj\nlactate,2.1,0.001\npyruvate,high,0.01\n'),
  });
  await expect(page.getByRole('status')).toHaveText(w.badLine);
});

test('the visitor can switch language without losing the analysis', async ({ page, locale }) => {
  const w = words(locale);
  await openExample(page, w.example);
  await page.getByRole('button', { name: w.other }).click();
  await expect(page.getByRole('button', { name: w.otherExample })).toBeVisible();
  await expect(page.getByRole('link', { name: 'Glycolysis' }).first()).toBeVisible();
  await page.reload();
  await expect(page.getByRole('button', { name: w.otherExample })).toBeVisible();
});

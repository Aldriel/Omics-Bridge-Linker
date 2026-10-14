import { describe, expect, it, vi } from 'vitest';
import {
  ApiError,
  MAX_UPLOAD_BYTES,
  createWorkspace,
  downloadReport,
  downloadTable,
  firstFile,
  openExample,
  parseNumber,
  reactomeUrl,
  saveBlob,
  saveSettings,
  settingsError,
  uploadTable,
} from './api';
import type { Workspace } from './types';

const workspace = { id: 'w1' } as Workspace;
const settings = {
  maxAdjustedP: 0.05,
  minAbsLog2FoldChange: 1,
  background: 'REACTOME',
  hubLimit: 150,
} as const;

describe('api', () => {
  it('reads a workspace and translates failures', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json(workspace)),
    );
    await expect(openExample()).resolves.toMatchObject({ id: 'w1' });
    await createWorkspace();
    await uploadTable('w1', 'genes', new File(['id\tlog2FC'], 'genes.tsv'));
    await saveSettings('w1', settings);

    vi.mocked(fetch).mockResolvedValue(new Response('nope', { status: 500, statusText: '' }));
    await expect(openExample()).rejects.toMatchObject({ code: 'UNEXPECTED', message: 'Error' });
    vi.mocked(fetch).mockResolvedValue(new Response('nope', { status: 500, statusText: 'Down' }));
    await expect(openExample()).rejects.toMatchObject({ message: 'Down', line: 0 });
    vi.mocked(fetch).mockResolvedValue(Response.json({}, { status: 400, statusText: 'Bad' }));
    await expect(downloadTable('w1', 'pathways')).rejects.toMatchObject({
      code: 'UNEXPECTED',
      message: 'Bad',
    });
    vi.mocked(fetch).mockResolvedValue(
      Response.json({ message: 'missing' }, { status: 400, statusText: 'Bad' }),
    );
    await expect(downloadReport('w1', 'en', 'x')).rejects.toBeInstanceOf(ApiError);
    vi.mocked(fetch).mockResolvedValue(
      Response.json({ code: 'BAD_NUMBER', message: '', line: 4 }, { status: 400 }),
    );
    await expect(uploadTable('w1', 'metabolites', new File(['x'], 'm.csv'))).rejects.toMatchObject({
      code: 'BAD_NUMBER',
      message: 'Error',
      line: 4,
    });

    vi.mocked(fetch).mockResolvedValue(new Response('pathway_id', { status: 200 }));
    expect((await downloadTable('w1', 'crossroads')).size).toBe(10);
    vi.mocked(fetch).mockResolvedValue(new Response('%PDF-real', { status: 200 }));
    const pdf = await downloadReport('w1', 'fr', '');
    expect(pdf.size).toBe(9);
    saveBlob(pdf, 'Omics-Bridge.pdf');
    expect(URL.createObjectURL).toHaveBeenCalled();
  });

  it('refuses a file larger than the server limit before any request', async () => {
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
    const big = new File(['x'], 'big.tsv');
    Object.defineProperty(big, 'size', { value: MAX_UPLOAD_BYTES + 1 });
    await expect(uploadTable('w1', 'genes', big)).rejects.toMatchObject({ code: 'TOO_LARGE' });
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('checks files, numbers and links before a request', () => {
    expect(firstFile(null)).toBeNull();
    expect(firstFile({ length: 0 } as FileList)).toBeNull();
    const file = new File(['a'], 'a.tsv');
    expect(firstFile({ length: 1, 0: file } as unknown as FileList)).toBe(file);
    expect(parseNumber(' 0,01 ')).toBe(0.01);
    expect(parseNumber('2')).toBe(2);
    expect(parseNumber('')).toBeNaN();
    expect(parseNumber('abc')).toBeNaN();
    expect(reactomeUrl('R-HSA-70171')).toBe('https://reactome.org/content/detail/R-HSA-70171');
    expect(reactomeUrl('javascript:alert(1)')).toBeNull();
    expect(reactomeUrl('R-HSA-1x')).toBeNull();
  });
});

describe('thresholds checked before a request', () => {
  it.each([
    [0.05, 1, 150, null],
    [1, 0, 1, null],
    [1e-6, 20, 100_000, null],
    [Number.NaN, 1, 150, 'NUMBER'],
    [0.05, Number.POSITIVE_INFINITY, 150, 'NUMBER'],
    [0.05, 1, Number.NaN, 'NUMBER'],
    [0, 1, 150, 'P_VALUE'],
    [1.01, 1, 150, 'P_VALUE'],
    [0.05, -0.1, 150, 'FOLD_CHANGE'],
    [0.05, 20.1, 150, 'FOLD_CHANGE'],
    [0.05, 1, 0, 'HUB_LIMIT'],
    [0.05, 1, 100_001, 'HUB_LIMIT'],
    [0.05, 1, 1.5, 'HUB_LIMIT'],
  ])('p %s, fold %s and hub %s give %s', (p, fold, hub, expected) => {
    expect(settingsError(p, fold, hub)).toBe(expected);
  });
});

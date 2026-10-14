import { beforeEach, describe, expect, it, vi } from 'vitest';
import {
  EXAMPLE_ID,
  createWorkspace,
  downloadReport,
  downloadTable,
  openExample,
  saveSettings,
  uploadTable,
} from './api';

/** The exact requests the REST server expects. */
describe('requests sent to the server', () => {
  beforeEach(() => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => Response.json({ id: 'w1' })),
    );
  });

  function call(index = 0): [string, RequestInit | undefined] {
    const [url, init] = vi.mocked(fetch).mock.calls[index];
    return [String(url), init];
  }

  it('the example is opened by its id as JSON', async () => {
    await openExample();
    const [url, init] = call();
    expect(url).toBe('/api/workspaces');
    expect(init?.method).toBe('POST');
    expect(new Headers(init?.headers).get('Content-Type')).toBe('application/json');
    expect(JSON.parse(String(init?.body))).toEqual({ example: EXAMPLE_ID });
    expect(EXAMPLE_ID).toBe('warburg-hypoxia');
  });

  it('an empty workspace is opened with an empty JSON object', async () => {
    await createWorkspace();
    expect(JSON.parse(String(call()[1]?.body))).toEqual({});
  });

  it.each([
    ['tumour vs normal.tsv', 'tumour%20vs%20normal.tsv'],
    ['a&b=c.csv', 'a%26b%3Dc.csv'],
    ['échantillon#2.txt', '%C3%A9chantillon%232.txt'],
  ])('the table name %s is sent encoded with a PUT', async (name, encoded) => {
    const file = new File(['id\tlog2FC'], name);
    await uploadTable('w1', 'metabolites', file);
    const [url, init] = call();
    expect(url).toBe(`/api/workspaces/w1/metabolites?name=${encoded}`);
    expect(init?.method).toBe('PUT');
    expect(init?.body).toBe(file);
  });

  it('settings are replaced with a PUT', async () => {
    const settings = {
      maxAdjustedP: 0.01,
      minAbsLog2FoldChange: 2,
      background: 'MEASURED',
      hubLimit: 80,
    } as const;
    await saveSettings('w1', settings);
    const [url, init] = call();
    expect(url).toBe('/api/workspaces/w1/settings');
    expect(init?.method).toBe('PUT');
    expect(JSON.parse(String(init?.body))).toEqual(settings);
  });

  it('the report title and language travel in the query', async () => {
    vi.mocked(fetch).mockResolvedValue(new Response('%PDF-1.7', { status: 200 }));
    await downloadReport('w1', 'fr', 'Tumeur & normal');
    const query = new URL(call()[0], 'http://x').searchParams;
    expect(query.get('language')).toBe('fr');
    expect(query.get('title')).toBe('Tumeur & normal');
  });

  it.each(['pathways', 'crossroads'] as const)('the %s table is named in the query', async (t) => {
    vi.mocked(fetch).mockResolvedValue(new Response('x', { status: 200 }));
    await downloadTable('w9', t);
    expect(call()[0]).toBe(`/api/workspaces/w9/export?table=${t}`);
  });
});

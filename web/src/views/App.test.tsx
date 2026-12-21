import { fireEvent, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { analysis, workspace } from '../test/fixtures';
import { App } from './App';

let mode = 'ok';
const empty = {
  ...workspace,
  genesFile: '',
  metabolitesFile: '',
  simulated: false,
  analysis: null,
};
const mapped = {
  ...workspace,
  simulated: false,
  analysis: {
    ...analysis,
    genes: { ...analysis.genes, unmapped: [], unmappedCount: 0 },
    metabolites: { ...analysis.metabolites, unmapped: [], unmappedCount: 0 },
  },
};

beforeEach(() => {
  mode = 'ok';
  localStorage.setItem('omicsbridge-language', 'en');
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string, init?: RequestInit) => {
      const path = String(url);
      if (mode === 'throw') {
        throw new Error('down');
      }
      if (mode === 'expired') {
        return Response.json({ code: 'EXPIRED', message: 'gone' }, { status: 410 });
      }
      if (path.includes('/report')) {
        if (mode === 'pdf-error') {
          return Response.json({ code: 'NO_TABLE', message: 'no' }, { status: 400 });
        }
        return new Response(new Blob(['%PDF']), { status: 200 });
      }
      if (path.includes('/export')) {
        return new Response(new Blob(['pathway_id']), { status: 200 });
      }
      if (path.includes('/genes') || path.includes('/metabolites')) {
        if (mode === 'bad-table') {
          return Response.json({ code: 'BAD_NUMBER', message: 'x', line: 3 }, { status: 400 });
        }
        return Response.json({ ...workspace, simulated: false, genesFile: 'mine.tsv' });
      }
      if (init?.method === 'PUT') {
        const quiet = { ...analysis, status: 'NO_DIFFERENTIAL', pathways: [], crossroads: [] };
        return Response.json({
          ...workspace,
          simulated: false,
          analysis: { ...quiet, network: { nodes: [], edges: [] } },
          settings: JSON.parse(String(init.body)),
        });
      }
      if (String(init?.body).includes('example')) {
        return Response.json(mode === 'mapped' ? mapped : workspace);
      }
      return Response.json(empty);
    }),
  );
});

describe('App', () => {
  it('links the example and shows the three views in both languages', async () => {
    const user = userEvent.setup();
    render(<App />);
    expect(screen.getByRole('status').textContent).toBe(
      'Open a gene table, a metabolite table, or the simulated example.',
    );
    await user.click(screen.getByRole('button', { name: 'Export the pathways' }));
    expect(screen.getByText('Open a table first.')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Apply' }));
    expect(screen.getByText('Open a table first.')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: /simulated example/ }));
    expect(screen.getByRole('status').textContent).toContain('not patient data');
    expect(screen.getByText('warburg_genes_DESeq2.tsv')).toBeTruthy();
    expect(screen.getByText(/LOC105379/)).toBeTruthy();
    const glycolysis = screen.getByRole('link', { name: 'Glycolysis' });
    expect(glycolysis.getAttribute('href')).toBe('https://reactome.org/content/detail/R-HSA-70171');
    expect(screen.getByRole('cell', { name: '1.20e-12' })).toBeTruthy();
    expect(screen.getByRole('cell', { name: '0/10' })).toBeTruthy();
    expect(screen.getByRole('cell', { name: 'Odd pathway' })).toBeTruthy();
    await user.click(screen.getByRole('tab', { name: 'Crossroads' }));
    expect(screen.getByRole('tab', { name: 'Crossroads' }).getAttribute('aria-selected')).toBe(
      'true',
    );
    expect(screen.getByText(/\+1 same participants/)).toBeTruthy();
    expect(screen.getByRole('cell', { name: 'LDHA (+2.80)' })).toBeTruthy();
    expect(screen.getByRole('cell', { name: 'Mixed' })).toBeTruthy();
    expect(screen.getByRole('cell', { name: 'Opposite directions' })).toBeTruthy();
    await user.click(screen.getByRole('tab', { name: 'Network' }));
    const network = screen.getByRole('img', { name: /Crossroad network/ });
    expect(within(network).getByText('lactate')).toBeTruthy();
    expect(within(network).getByText('Genes')).toBeTruthy();
    expect(network.querySelectorAll('line')).toHaveLength(3);
    expect(network.querySelector('a')?.getAttribute('href')).toContain('R-HSA-70510');
    expect(within(network).getByText('LDHA (+2.80)')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'User guide' }));
    expect(screen.getByText(/CC BY 4.0/)).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'User guide' }));
    await user.click(screen.getByRole('button', { name: 'Larger text' }));
    await user.click(screen.getByRole('button', { name: 'Smaller text' }));
    await user.click(screen.getByRole('button', { name: 'French' }));
    expect(screen.getByRole('tab', { name: 'Réseau' })).toBeTruthy();
    expect(screen.getByRole('status').textContent).toContain('pas des données de patients');
    await user.click(screen.getByRole('button', { name: 'Anglais' }));
    expect(screen.getByRole('link', { name: /Metabolix/ })).toBeTruthy();
    expect(screen.getByRole('link', { name: 'support@metabolix.ca' })).toBeTruthy();
    expect(screen.queryByRole('link', { name: /Ko-fi/ })).toBeNull();
    expect(screen.queryByRole('link', { name: 'contact@maximeethier.com' })).toBeNull();
  });

  it('checks the thresholds, saves the results and explains failures', async () => {
    const user = userEvent.setup();
    render(<App />);
    await user.click(screen.getByRole('button', { name: /simulated example/ }));
    const p = screen.getByLabelText('Max adjusted p');
    await user.clear(p);
    await user.type(p, 'nope');
    await user.click(screen.getByRole('button', { name: 'Apply' }));
    expect(screen.getByText('Enter a number.')).toBeTruthy();
    await user.clear(p);
    await user.type(p, '2');
    await user.click(screen.getByRole('button', { name: 'Apply' }));
    expect(screen.getByText(/at most 1/)).toBeTruthy();
    await user.clear(p);
    await user.type(p, '0,01');
    await user.clear(screen.getByLabelText('Min |log2FC|'));
    await user.type(screen.getByLabelText('Min |log2FC|'), '2');
    await user.clear(screen.getByLabelText('Crossroad hub limit'));
    await user.type(screen.getByLabelText('Crossroad hub limit'), '80');
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: 'Apply' }));
    expect(screen.getByRole('status').textContent).toContain('No feature passes');
    expect((screen.getByLabelText('Crossroad hub limit') as HTMLInputElement).value).toBe('80');
    expect((screen.getByRole('checkbox') as HTMLInputElement).checked).toBe(true);
    expect(screen.getByText('Nothing to show with these thresholds.')).toBeTruthy();
    await user.click(screen.getByRole('tab', { name: 'Crossroads' }));
    expect(screen.getByText('Nothing to show with these thresholds.')).toBeTruthy();
    await user.click(screen.getByRole('tab', { name: 'Network' }));
    expect(screen.getByText('Nothing to show with these thresholds.')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: /simulated example/ }));
    await user.click(screen.getByRole('button', { name: 'Export the pathways' }));
    expect(screen.getByText('Saved.')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Export the crossroads' }));
    await user.type(screen.getByLabelText('Report title'), 'Hypoxia');
    await user.click(screen.getByRole('button', { name: 'Save the PDF' }));
    expect(screen.getByText('Saved.')).toBeTruthy();
    mode = 'pdf-error';
    await user.click(screen.getByRole('button', { name: 'Save the PDF' }));
    expect(screen.getByText('Open a table first.')).toBeTruthy();
    mode = 'throw';
    await user.click(screen.getByRole('button', { name: /simulated example/ }));
    expect(screen.getByText('The request failed.')).toBeTruthy();
    mode = 'expired';
    await user.click(screen.getByRole('button', { name: 'Apply' }));
    expect(screen.getByText(/session expired/)).toBeTruthy();
    expect(screen.queryByRole('tab')).toBeNull();
  });

  it('uploads each table into one workspace and names the faulty line', async () => {
    const user = userEvent.setup();
    render(<App />);
    const genes = screen.getByLabelText('Gene table');
    fireEvent.change(genes, { target: { files: null } });
    fireEvent.change(genes, { target: { files: [] } });
    mode = 'bad-table';
    await user.upload(genes, new File(['id\tlog2FC\nA\tx'], 'bad.tsv'));
    expect(screen.getByRole('status').textContent).toBe('Line 3: A value is not a number.');
    mode = 'ok';
    await user.upload(genes, new File(['id\tlog2FC\nLDHA\t2'], 'mine.tsv'));
    expect(screen.getByText('mine.tsv')).toBeTruthy();
    await user.upload(
      screen.getByLabelText('Metabolite table'),
      new File(['id,log2FC\nlactate,2'], 'plasma.csv'),
    );
    const calls = vi.mocked(fetch).mock.calls.map(([url]) => String(url));
    expect(calls.filter((url) => url === '/api/workspaces')).toHaveLength(2);
    expect(calls.some((url) => url.startsWith('/api/workspaces/w1/metabolites'))).toBe(true);
  });

  it('hides the unmapped sentence when every identifier was recognised', async () => {
    const user = userEvent.setup();
    mode = 'mapped';
    render(<App />);
    await user.click(screen.getByRole('button', { name: /simulated example/ }));
    expect(screen.getByRole('tab', { name: 'Enriched pathways' })).toBeTruthy();
    expect(screen.queryByText(/Identifiers unknown to Reactome/)).toBeNull();
  });
});

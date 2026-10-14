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

import { useEffect, useState } from 'react';
import { describe, errorText, texts, unmappedText } from '../i18n/copy';
import {
  ApiError,
  createWorkspace,
  downloadReport,
  downloadTable,
  firstFile,
  openExample,
  parseNumber,
  saveBlob,
  saveSettings,
  settingsError,
  uploadTable,
  type ResultTable,
} from '../model/api';
import {
  initialFont,
  initialLanguage,
  saveFont,
  saveLanguage,
  stepFont,
  type Lang,
} from '../model/preferences';
import type { Layer, Workspace } from '../model/types';
import { Footer } from './Footer';
import { NetworkView } from './NetworkView';
import { CrossroadTable, PathwayTable } from './ResultTables';

type Tab = 'pathways' | 'crossroads' | 'network';

/** The whole page: the tables, the thresholds, the three result views and the footer. */
export function App() {
  const [language, setLanguage] = useState<Lang>(() => initialLanguage(navigator.language));
  const [font, setFont] = useState(initialFont);
  const [workspace, setWorkspace] = useState<Workspace | null>(null);
  const [maxP, setMaxP] = useState('0.05');
  const [minFold, setMinFold] = useState('1');
  const [hubLimit, setHubLimit] = useState('150');
  const [measured, setMeasured] = useState(false);
  const [title, setTitle] = useState('');
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  const [guide, setGuide] = useState(false);
  const [tab, setTab] = useState<Tab>('pathways');
  const text = texts(language);

  useEffect(() => {
    document.documentElement.lang = language;
    document.documentElement.style.fontSize = `${font}px`;
  }, [language, font]);

  function choose(next: Lang) {
    setLanguage(next);
    saveLanguage(next);
  }

  function resize(delta: number) {
    const next = stepFont(font, delta);
    setFont(next);
    saveFont(next);
  }

  function accept(next: Workspace) {
    setWorkspace(next);
    setMaxP(String(next.settings.maxAdjustedP));
    setMinFold(String(next.settings.minAbsLog2FoldChange));
    setHubLimit(String(next.settings.hubLimit));
    setMeasured(next.settings.background === 'MEASURED');
    setMessage('');
  }

  function fail(error: unknown) {
    const code = error instanceof ApiError ? error.code : 'unknown';
    const line = error instanceof ApiError ? error.line : 0;
    if (code === 'EXPIRED' || code === 'NOT_FOUND') {
      setWorkspace(null);
    }
    setMessage(errorText(texts(language), code, line));
  }

  /** Runs one request with the busy flag set, then shows its result or its error. */
  async function run(request: () => Promise<Workspace>) {
    setBusy(true);
    try {
      accept(await request());
    } catch (error) {
      fail(error);
    } finally {
      setBusy(false);
    }
  }

  function upload(layer: Layer, file: File | null) {
    if (!file) {
      return;
    }
    void run(async () => {
      const target = workspace ?? (await createWorkspace());
      return uploadTable(target.id, layer, file);
    });
  }

  function apply() {
    const p = parseNumber(maxP);
    const fold = parseNumber(minFold);
    const hub = parseNumber(hubLimit);
    const problem = settingsError(p, fold, hub);
    if (problem) {
      setMessage(errorText(text, problem));
      return;
    }
    if (!workspace) {
      setMessage(errorText(text, 'NO_TABLE'));
      return;
    }
    void run(() =>
      saveSettings(workspace.id, {
        maxAdjustedP: p,
        minAbsLog2FoldChange: fold,
        background: measured ? 'MEASURED' : 'REACTOME',
        hubLimit: hub,
      }),
    );
  }

  async function save(kind: ResultTable | 'pdf') {
    if (!workspace?.analysis) {
      setMessage(errorText(text, 'NO_TABLE'));
      return;
    }
    try {
      if (kind === 'pdf') {
        saveBlob(await downloadReport(workspace.id, language, title), 'Omics-Bridge.pdf');
      } else {
        saveBlob(await downloadTable(workspace.id, kind), `Omics-Bridge-${kind}.tsv`);
      }
      setMessage(text.saved);
    } catch (error) {
      fail(error);
    }
  }

  const analysis = workspace?.analysis ?? null;
  const status = busy ? text.working : message || (workspace ? describe(text, workspace) : '');
  const tabs: [Tab, string][] = [
    ['pathways', text.tabPathways],
    ['crossroads', text.tabCrossroads],
    ['network', text.tabNetwork],
  ];

  return (
    <div className="app">
      <header className="toolbar">
        <h1>
          {text.title} <span className="visually-hidden">{__APP_VERSION__}</span>
        </h1>
        <button type="button" onClick={() => choose('fr')}>
          {text.french}
        </button>
        <button type="button" onClick={() => choose('en')}>
          {text.english}
        </button>
        <button type="button" onClick={() => resize(-1)}>
          {text.smaller}
        </button>
        <button type="button" onClick={() => resize(1)}>
          {text.larger}
        </button>
        <button type="button" aria-expanded={guide} onClick={() => setGuide((value) => !value)}>
          {text.guideButton}
        </button>
      </header>
      <p className="intro">{text.intro}</p>
      {guide ? (
        <div className="guide">
          {text.guide.map((paragraph) => (
            <p key={paragraph}>{paragraph}</p>
          ))}
        </div>
      ) : null}
      <section className="panel">
        <button type="button" className="primary" onClick={() => void run(openExample)}>
          {text.example}
        </button>
        {(['genes', 'metabolites'] as const).map((layer) => {
          const name = layer === 'genes' ? text.genes : text.metabolites;
          const file = layer === 'genes' ? workspace?.genesFile : workspace?.metabolitesFile;
          return (
            <label key={layer} className="upload">
              <span>{name}</span>
              <span className="choose" aria-hidden="true">
                {text.choose}
              </span>
              <input
                aria-label={name}
                type="file"
                accept=".tsv,.csv,.txt,.tab"
                onChange={(event) => {
                  const chosen = firstFile(event.target.files);
                  event.target.value = '';
                  upload(layer, chosen);
                }}
              />
              <span className="file-name">{file || text.noTable}</span>
            </label>
          );
        })}
      </section>
      <section className="panel fields">
        <label>
          {text.maxP}
          <input
            aria-label={text.maxP}
            inputMode="decimal"
            value={maxP}
            onChange={(event) => setMaxP(event.target.value)}
          />
        </label>
        <label>
          {text.minFold}
          <input
            aria-label={text.minFold}
            inputMode="decimal"
            value={minFold}
            onChange={(event) => setMinFold(event.target.value)}
          />
        </label>
        <label>
          {text.hubLimit}
          <input
            aria-label={text.hubLimit}
            inputMode="numeric"
            value={hubLimit}
            onChange={(event) => setHubLimit(event.target.value)}
          />
        </label>
        <label>
          <input
            type="checkbox"
            checked={measured}
            onChange={(event) => setMeasured(event.target.checked)}
          />
          {text.measured}
        </label>
        <button type="button" onClick={() => apply()}>
          {text.apply}
        </button>
      </section>
      <section className="panel fields">
        <button type="button" onClick={() => void save('pathways')}>
          {text.exportPathways}
        </button>
        <button type="button" onClick={() => void save('crossroads')}>
          {text.exportCrossroads}
        </button>
        <label>
          {text.titleField}
          <input
            aria-label={text.titleField}
            value={title}
            onChange={(event) => setTitle(event.target.value)}
          />
        </label>
        <button type="button" onClick={() => void save('pdf')}>
          {text.report}
        </button>
      </section>
      <p role="status" className="status" aria-busy={busy}>
        {status || text.empty}
      </p>
      {analysis ? (
        <>
          {unmappedText(text, analysis) ? (
            <p className="unmapped">{unmappedText(text, analysis)}</p>
          ) : null}
          <div role="tablist" className="tabs">
            {tabs.map(([id, name]) => (
              <button
                key={id}
                type="button"
                role="tab"
                aria-selected={tab === id}
                onClick={() => setTab(id)}
              >
                {name}
              </button>
            ))}
          </div>
          <div role="tabpanel" className="tab-panel">
            {tab === 'pathways' ? <PathwayTable text={text} rows={analysis.pathways} /> : null}
            {tab === 'crossroads' ? (
              <CrossroadTable text={text} rows={analysis.crossroads} />
            ) : null}
            {tab === 'network' ? <NetworkView text={text} network={analysis.network} /> : null}
          </div>
        </>
      ) : null}
      <Footer language={language} />
    </div>
  );
}

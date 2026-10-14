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

import type { AnalysisSettings, Layer, Workspace } from './types';

/** Id of the simulated hypoxic tumour on the server. */
export const EXAMPLE_ID = 'warburg-hypoxia';

/** Largest table the server accepts, in bytes. */
export const MAX_UPLOAD_BYTES = 20 * 1024 * 1024;

/** The two result tables the server exports. */
export type ResultTable = 'pathways' | 'crossroads';

/** Failure of a request, with the stable code the interface translates. */
export class ApiError extends Error {
  readonly code: string;
  /** 1-based line of a table error, or 0. */
  readonly line: number;

  constructor(code: string, message: string, line = 0) {
    super(message);
    this.code = code;
    this.line = line;
  }
}

/** Opens the simulated hypoxic tumour. */
export async function openExample(): Promise<Workspace> {
  return createWorkspace({ example: EXAMPLE_ID });
}

/**
 * Opens a workspace on the server.
 *
 * @param body empty, or the example to load
 */
export async function createWorkspace(body: { example?: string } = {}): Promise<Workspace> {
  const response = await fetch('/api/workspaces', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  return readJson(response);
}

/**
 * Sends one table and returns the new integration. The file is refused before any request when
 * it is larger than the server limit.
 *
 * @param id workspace id
 * @param layer genes or metabolites
 * @param file the file chosen by the visitor
 */
export async function uploadTable(id: string, layer: Layer, file: File): Promise<Workspace> {
  if (file.size > MAX_UPLOAD_BYTES) {
    throw new ApiError('TOO_LARGE', 'The file is too large.');
  }
  const response = await fetch(
    `/api/workspaces/${id}/${layer}?name=${encodeURIComponent(file.name)}`,
    { method: 'PUT', headers: { 'Content-Type': 'text/plain; charset=utf-8' }, body: file },
  );
  return readJson(response);
}

/**
 * Replaces the settings and returns the new integration.
 *
 * @param id workspace id
 * @param settings the choices
 */
export async function saveSettings(id: string, settings: AnalysisSettings): Promise<Workspace> {
  const response = await fetch(`/api/workspaces/${id}/settings`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(settings),
  });
  return readJson(response);
}

/**
 * Downloads one result table as tab-separated text.
 *
 * @param id workspace id
 * @param table pathways or crossroads
 */
export async function downloadTable(id: string, table: ResultTable): Promise<Blob> {
  const response = await fetch(`/api/workspaces/${id}/export?table=${table}`);
  if (!response.ok) {
    throw await toError(response);
  }
  return response.blob();
}

/**
 * Downloads the PDF report.
 *
 * @param id workspace id
 * @param language fr or en
 * @param title title typed by the visitor
 */
export async function downloadReport(id: string, language: string, title: string): Promise<Blob> {
  const params = new URLSearchParams({ language, title });
  const response = await fetch(`/api/workspaces/${id}/report?${params}`);
  if (!response.ok) {
    throw await toError(response);
  }
  return response.blob();
}

/**
 * Starts a download in the browser.
 *
 * @param blob file contents
 * @param name proposed file name
 */
export function saveBlob(blob: Blob, name: string): void {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = name;
  link.click();
  URL.revokeObjectURL(url);
}

/**
 * First file of a picker, or null when the visitor cancelled.
 *
 * @param list the files from the input
 */
export function firstFile(list: FileList | null): File | null {
  if (!list || list.length === 0) {
    return null;
  }
  return list[0];
}

/**
 * Page of a pathway or a reaction on the Reactome website, or null for anything else.
 *
 * @param id stable identifier such as R-HSA-70171
 */
export function reactomeUrl(id: string): string | null {
  return /^R-HSA-\d+$/.test(id) ? `https://reactome.org/content/detail/${id}` : null;
}

/**
 * Reads a number typed with a decimal point or a decimal comma.
 *
 * @param text what the visitor typed
 * @returns the number, or NaN
 */
export function parseNumber(text: string): number {
  const clean = text.trim().replace(',', '.');
  return clean === '' ? Number.NaN : Number(clean);
}

/**
 * Stable code for out-of-range thresholds, or null when the server would accept them. The
 * ranges are those of the Java AnalysisSettings record.
 *
 * @param maxP largest adjusted p-value
 * @param minFold smallest absolute log2 fold change
 * @param hubLimit metabolites in more reactions are left out of the crossroads
 */
export function settingsError(maxP: number, minFold: number, hubLimit: number): string | null {
  if (![maxP, minFold, hubLimit].every(Number.isFinite)) {
    return 'NUMBER';
  }
  if (maxP <= 0 || maxP > 1) {
    return 'P_VALUE';
  }
  if (minFold < 0 || minFold > 20) {
    return 'FOLD_CHANGE';
  }
  if (!Number.isInteger(hubLimit) || hubLimit < 1 || hubLimit > 100_000) {
    return 'HUB_LIMIT';
  }
  return null;
}

async function readJson(response: Response): Promise<Workspace> {
  if (!response.ok) {
    throw await toError(response);
  }
  return (await response.json()) as Workspace;
}

async function toError(response: Response): Promise<ApiError> {
  try {
    const body = (await response.json()) as { code?: string; message?: string; line?: number };
    const code = body.code ?? 'UNEXPECTED';
    const message = body.message ?? response.statusText;
    return new ApiError(code, message || 'Error', body.line ?? 0);
  } catch {
    return new ApiError('UNEXPECTED', response.statusText || 'Error');
  }
}

import { describe, expect, it } from 'vitest';
import { describe as summary, errorText, texts, unmappedText } from './copy';
import { analysis, workspace } from '../test/fixtures';

describe('copy', () => {
  const english = texts('en');
  const french = texts('fr');

  it('describes a workspace in both languages', () => {
    expect(summary(english, workspace)).toBe(
      'Genes: 900 rows, 897 recognised, 23 differential. ' +
        'Metabolites: 40 rows, 39 recognised, 13 differential. ' +
        '1 significant pathways (q ≤ 0.05), 2 crossroads. ' +
        'Simulated demonstration, not patient data.',
    );
    expect(summary(french, { ...workspace, simulated: false })).toContain('2 carrefours.');
    expect(summary(english, { ...workspace, analysis: null })).toBe(english.empty);
    const quiet = { ...analysis, status: 'NO_DIFFERENTIAL' as const };
    expect(summary(english, { ...workspace, analysis: quiet })).toContain(
      'No feature passes the thresholds.',
    );
  });

  it('lists the unknown identifiers and says when the list is cut', () => {
    expect(unmappedText(english, analysis)).toBe(
      'Identifiers unknown to Reactome (5): LOC105379, novel_transcript_7, Unknown m/z 245.0921, …',
    );
    const none = {
      ...analysis,
      genes: { ...analysis.genes, unmapped: [], unmappedCount: 0 },
      metabolites: { ...analysis.metabolites, unmapped: [], unmappedCount: 0 },
    };
    expect(unmappedText(english, none)).toBe('');
    const exact = {
      ...none,
      genes: { ...analysis.genes, unmapped: ['X'], unmappedCount: 1 },
    };
    expect(unmappedText(french, exact)).toBe('Identifiants inconnus de Reactome (1) : X');
  });

  it('names the line of a table error', () => {
    expect(errorText(english, 'BAD_NUMBER', 3)).toBe('Line 3: A value is not a number.');
    expect(errorText(french, 'BAD_NUMBER', 3)).toBe('Ligne 3 : Une valeur n’est pas un nombre.');
    expect(errorText(english, 'OTHER')).toBe(english.errors.unknown);
  });
});

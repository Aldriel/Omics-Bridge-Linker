import { describe, expect, it } from 'vitest';
import { errorText, texts, type Copy } from './copy';

/** Codes the Java core and server can send; each must have a sentence in both languages. */
const ERRORS = [
  'EMPTY',
  'TOO_MANY_ROWS',
  'NO_FOLD_CHANGE',
  'BAD_NUMBER',
  'P_VALUE',
  'FOLD_CHANGE',
  'HUB_LIMIT',
  'TOO_LARGE',
  'EXPIRED',
  'NOT_FOUND',
  'NO_TABLE',
  'NUMBER',
];
const STATUSES = ['NO_MAPPED', 'NO_DIFFERENTIAL', 'NO_PATHWAY'];
const AGREEMENTS = ['SAME', 'OPPOSITE', 'MIXED'];

const french = texts('fr');
const english = texts('en');

describe('French and English copy', () => {
  it.each(Object.keys(english) as (keyof Copy)[])('both languages define %s', (key) => {
    expect(french[key]).toBeTruthy();
    expect(english[key]).toBeTruthy();
  });

  it.each(ERRORS)('the error %s has its own sentence', (code) => {
    expect(errorText(english, code)).not.toBe(english.errors.unknown);
    expect(errorText(french, code)).not.toBe(french.errors.unknown);
  });

  it.each(STATUSES)('the outcome %s is explained differently in each language', (code) => {
    expect(english.statuses[code]).toBeTruthy();
    expect(french.statuses[code]).not.toBe(english.statuses[code]);
  });

  it.each(AGREEMENTS)('the agreement %s is translated', (code) => {
    expect(french.agreements[code]).not.toBe(english.agreements[code]);
  });

  it('both languages translate the same error codes', () => {
    expect(Object.keys(french.errors).sort()).toEqual(Object.keys(english.errors).sort());
  });

  it('the guide has the same paragraphs in both languages', () => {
    expect(french.guide).toHaveLength(english.guide.length);
    expect(french.guide.join(' ')).toContain('Reactome');
  });

  it('the buttons a visitor clicks differ between languages', () => {
    for (const key of ['example', 'apply', 'exportPathways', 'report', 'guideButton'] as const) {
      expect(french[key]).not.toBe(english[key]);
    }
  });

  it('the simulated warning is explicit in both languages', () => {
    expect(english.simulated).toMatch(/simulated/i);
    expect(french.simulated).toMatch(/simulée/i);
  });
});

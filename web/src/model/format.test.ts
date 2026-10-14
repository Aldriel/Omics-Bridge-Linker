import { describe, expect, it } from 'vitest';
import {
  MAX_NAMES,
  color,
  hits,
  participants,
  scientific,
  shorten,
  signed,
  toNumber,
} from './format';

describe('formatting of the results', () => {
  it('reads the non-finite numbers Jackson sends as strings', () => {
    expect(toNumber(1.5)).toBe(1.5);
    expect(toNumber('NaN')).toBeNaN();
    expect(toNumber('Infinity')).toBe(Number.POSITIVE_INFINITY);
  });

  it('writes p-values in scientific notation and fold changes with a sign', () => {
    expect(scientific(0.0015)).toBe('1.50e-3');
    expect(scientific(Number.NaN)).toBe('');
    expect(signed(2.8)).toBe('+2.80');
    expect(signed(0)).toBe('+0.00');
    expect(signed(-1)).toBe('-1.00');
  });

  it('counts the hits and cuts long lists', () => {
    expect(hits([], 12)).toBe('0/12');
    expect(hits(['HK2', 'PKM'], 72)).toBe('2/72 · HK2, PKM');
    const many = Array.from({ length: MAX_NAMES + 1 }, (_, i) => `G${i}`);
    expect(hits(many, 40)).toBe('7/40 · G0, G1, G2, G3, G4, G5, …');
  });

  it('lists the participants with their change', () => {
    expect(
      participants([
        { id: '1', name: 'LDHA', log2FoldChange: 2.8, adjustedP: 0.01 },
        { id: '2', name: 'MCT4', log2FoldChange: -1, adjustedP: 0.01 },
      ]),
    ).toBe('LDHA (+2.80), MCT4 (-1.00)');
  });

  it('colours up in red, down in blue and the rest in grey', () => {
    expect(color(Number.NaN)).toBe('#d7dbe0');
    expect(color(0)).toBe('#d7dbe0');
    expect(color(1)).toBe('rgba(192, 57, 43, 0.4)');
    expect(color(-8)).toBe('rgba(44, 111, 187, 0.85)');
  });

  it('keeps labels short', () => {
    expect(shorten('lactate')).toBe('lactate');
    expect(shorten('x'.repeat(40))).toHaveLength(30);
    expect(shorten('abcdef', 4)).toBe('abc…');
  });
});

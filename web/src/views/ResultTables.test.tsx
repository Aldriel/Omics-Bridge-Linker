import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { texts } from '../i18n/copy';
import type { Crossroad } from '../model/types';
import { analysis } from '../test/fixtures';
import { CrossroadTable, ReactomeLink } from './ResultTables';

describe('result tables', () => {
  it('leaves a name without a Reactome id as plain text', () => {
    render(<ReactomeLink id="LDHA" name="LDHA" />);
    expect(screen.getByText('LDHA')).toBeTruthy();
    expect(screen.queryByRole('link')).toBeNull();
  });

  it('shows an unknown agreement as it arrived', () => {
    const row = {
      ...analysis.crossroads[1],
      agreement: 'UNKNOWN',
    } as unknown as Crossroad;
    render(<CrossroadTable text={texts('en')} rows={[row]} />);
    expect(screen.getByRole('cell', { name: 'UNKNOWN' })).toBeTruthy();
  });
});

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

import type { Copy } from '../i18n/copy';
import { reactomeUrl } from '../model/api';
import { hits, participants, scientific } from '../model/format';
import type { Crossroad, PathwayResult } from '../model/types';

/** A Reactome name linked to its page; anything that is not a Reactome id stays plain text. */
export function ReactomeLink({ id, name }: { id: string; name: string }) {
  const url = reactomeUrl(id);
  return url ? (
    <a href={url} target="_blank" rel="noopener noreferrer" title={id}>
      {name}
    </a>
  ) : (
    <>{name}</>
  );
}

/** Pathways with at least one differential member, most significant first. */
export function PathwayTable({ text, rows }: { text: Copy; rows: PathwayResult[] }) {
  if (rows.length === 0) {
    return <p className="empty">{text.noRows}</p>;
  }
  return (
    <div className="table-scroll">
      <table aria-label={text.tabPathways}>
        <thead>
          <tr>
            <th>{text.pathway}</th>
            <th>{text.category}</th>
            <th>{text.geneColumn}</th>
            <th>{text.metaboliteColumn}</th>
            <th>↑/↓</th>
            <th>{text.jointP}</th>
            <th>{text.q}</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.id} className={row.q <= 0.05 ? 'significant' : undefined}>
              <td>
                <ReactomeLink id={row.id} name={row.name} />
              </td>
              <td>{row.category}</td>
              <td>{hits(row.geneHits, row.geneSize)}</td>
              <td>{hits(row.metaboliteHits, row.metaboliteSize)}</td>
              <td>
                {row.up}/{row.down}
              </td>
              <td className="num">{scientific(row.p)}</td>
              <td className="num">{scientific(row.q)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

/** Reactions where a differential enzyme meets a differential metabolite, best first. */
export function CrossroadTable({ text, rows }: { text: Copy; rows: Crossroad[] }) {
  if (rows.length === 0) {
    return <p className="empty">{text.noRows}</p>;
  }
  return (
    <div className="table-scroll">
      <table aria-label={text.tabCrossroads}>
        <thead>
          <tr>
            <th>{text.reaction}</th>
            <th>{text.geneColumn}</th>
            <th>{text.metaboliteColumn}</th>
            <th>{text.agreement}</th>
            <th>{text.score}</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.reactionId}>
              <td>
                <ReactomeLink id={row.reactionId} name={row.name} />
                {row.related.length > 0 ? (
                  <span className="related">
                    {' '}
                    (+{row.related.length} {text.related})
                  </span>
                ) : null}
              </td>
              <td>{participants(row.genes)}</td>
              <td>{participants(row.metabolites)}</td>
              <td className={`agreement-${row.agreement.toLowerCase()}`}>
                {text.agreements[row.agreement] ?? row.agreement}
              </td>
              <td className="num">{row.score.toFixed(2)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

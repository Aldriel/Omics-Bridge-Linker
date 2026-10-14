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
import { color, shorten, signed, toNumber } from '../model/format';
import type { Network, NetworkNode } from '../model/types';

const WIDTH = 960;
const ROW = 30;
const MARGIN = 40;
const NODE_WIDTH = 230;
const NODE_HEIGHT = 22;
const COLUMN = { METABOLITE: 0, REACTION: 1, GENE: 2 } as const;

/** Centre of a column. The layout rows come from the Java core; this only scales them. */
function x(kind: NetworkNode['kind']): number {
  return [MARGIN + NODE_WIDTH / 2, WIDTH / 2, WIDTH - MARGIN - NODE_WIDTH / 2][COLUMN[kind]];
}

function y(row: number): number {
  return MARGIN + ROW / 2 + row * ROW;
}

/** One box; a reaction box links to its Reactome page. */
function Node({ node }: { node: NetworkNode }) {
  const change = toNumber(node.log2FoldChange);
  const reaction = node.kind === 'REACTION';
  const tip =
    reaction || !Number.isFinite(change) ? node.label : `${node.label} (${signed(change)})`;
  const box = (
    <g>
      <title>{tip}</title>
      <rect
        x={x(node.kind) - NODE_WIDTH / 2}
        y={y(node.row) - NODE_HEIGHT / 2}
        width={NODE_WIDTH}
        height={NODE_HEIGHT}
        rx={5}
        fill={reaction ? '#e8e2d4' : color(change)}
        stroke="#1c2430"
      />
      <text x={x(node.kind)} y={y(node.row)} textAnchor="middle" dominantBaseline="central">
        {shorten(node.label)}
      </text>
    </g>
  );
  const url = reaction ? reactomeUrl(node.id) : null;
  return url ? (
    <a href={url} target="_blank" rel="noopener noreferrer">
      {box}
    </a>
  ) : (
    box
  );
}

/**
 * The crossroads in three columns: metabolites on the left, reactions in the middle, genes on
 * the right.
 */
export function NetworkView({ text, network }: { text: Copy; network: Network }) {
  if (network.nodes.length === 0) {
    return <p className="empty">{text.noRows}</p>;
  }
  const rows = Math.max(...network.nodes.map((n) => n.row)) + 1;
  const height = MARGIN * 2 + rows * ROW;
  const byId = new Map(network.nodes.map((n) => [n.id, n]));
  return (
    <div className="network">
      <svg
        role="img"
        aria-label={text.networkCaption}
        viewBox={`0 0 ${WIDTH} ${height}`}
        width="100%"
        style={{ maxWidth: WIDTH }}
      >
        {text.columns.map((title, column) => (
          <text
            key={title}
            className="column-title"
            x={x((['METABOLITE', 'REACTION', 'GENE'] as const)[column])}
            y={MARGIN / 2}
            textAnchor="middle"
          >
            {title}
          </text>
        ))}
        {network.edges.map((edge) => {
          const reaction = byId.get(edge.reaction);
          const other = byId.get(edge.participant);
          if (!reaction || !other) {
            return null;
          }
          const side = other.kind === 'GENE' ? NODE_WIDTH / 2 : -NODE_WIDTH / 2;
          return (
            <line
              key={`${edge.reaction}-${edge.participant}`}
              x1={x(reaction.kind) + side}
              y1={y(reaction.row)}
              x2={x(other.kind) - side}
              y2={y(other.row)}
              stroke="#8a94a3"
            />
          );
        })}
        {network.nodes.map((node) => (
          <Node key={node.id} node={node} />
        ))}
      </svg>
    </div>
  );
}

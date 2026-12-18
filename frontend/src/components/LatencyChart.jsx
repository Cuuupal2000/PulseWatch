import React, { useState } from 'react';

export default function LatencyChart({ checks = [], thresholdMs = 900 }) {
  const [hoverIdx, setHoverIdx] = useState(null);

  if (!checks.length) {
    return <div className="chart-empty">Waiting for initial health check telemetry...</div>;
  }

  const width = 680;
  const height = 190;
  const padL = 44;
  const padR = 16;
  const padT = 18;
  const padB = 26;
  const innerW = width - padL - padR;
  const innerH = height - padT - padB;

  const maxVal = Math.max(
    thresholdMs * 1.15,
    ...checks.map((c) => c.latencyMs || 0),
    150
  );

  const pts = checks.map((c, i) => {
    const x = checks.length === 1 ? padL + innerW / 2 : padL + (i / (checks.length - 1)) * innerW;
    const y = padT + innerH - ((c.latencyMs || 0) / maxVal) * innerH;
    return { x, y, check: c };
  });

  const linePath = pts.map((p, i) => `${i === 0 ? 'M' : 'L'} ${p.x.toFixed(1)} ${p.y.toFixed(1)}`).join(' ');
  const areaPath = `${linePath} L ${pts[pts.length - 1].x.toFixed(1)} ${(padT + innerH).toFixed(1)} L ${pts[0].x.toFixed(1)} ${(padT + innerH).toFixed(1)} Z`;

  const thresholdY = padT + innerH - (thresholdMs / maxVal) * innerH;
  const active = hoverIdx != null && pts[hoverIdx] ? pts[hoverIdx] : pts[pts.length - 1];

  return (
    <div className="chart-wrap">
      <div className="chart-readout">
        <span>
          <strong>{active.check.latencyMs} ms</strong>
          {active.check.httpStatusCode ? ` · HTTP ${active.check.httpStatusCode}` : ''}
        </span>
        <span className={`pill-mini ${active.check.status}`}>{active.check.status}</span>
        <span className="muted-mono">
          {active.check.checkedAt ? new Date(active.check.checkedAt).toLocaleTimeString() : ''}
        </span>
      </div>

      <svg viewBox={`0 0 ${width} ${height}`} className="latency-svg" onMouseLeave={() => setHoverIdx(null)}>
        <defs>
          <linearGradient id="latFill" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#10b981" stopOpacity="0.35" />
            <stop offset="100%" stopColor="#10b981" stopOpacity="0.02" />
          </linearGradient>
        </defs>

        {/* Horizontal grid lines */}
        {[0, 0.5, 1].map((ratio) => {
          const y = padT + innerH * (1 - ratio);
          const label = Math.round(maxVal * ratio);
          return (
            <g key={ratio}>
              <line x1={padL} y1={y} x2={width - padR} y2={y} stroke="rgba(148,163,184,0.12)" strokeWidth="1" />
              <text x={padL - 8} y={y + 4} textAnchor="end" className="chart-axis-text">
                {label}ms
              </text>
            </g>
          );
        })}

        {/* Degraded threshold dashed line */}
        <line
          x1={padL}
          y1={thresholdY}
          x2={width - padR}
          y2={thresholdY}
          stroke="rgba(245, 158, 11, 0.45)"
          strokeDasharray="4 4"
          strokeWidth="1"
        />

        {/* Area & Line */}
        {pts.length > 1 && <path d={areaPath} fill="url(#latFill)" />}
        {pts.length > 1 && <path d={linePath} fill="none" stroke="#10b981" strokeWidth="2.2" />}

        {/* Interactive dots */}
        {pts.map((p, idx) => {
          const color = p.check.status === 'DOWN' ? '#f43f5e' : p.check.status === 'DEGRADED' ? '#f59e0b' : '#10b981';
          const isHovered = hoverIdx === idx;
          return (
            <g key={p.check.id || idx} onMouseEnter={() => setHoverIdx(idx)} style={{ cursor: 'pointer' }}>
              <circle cx={p.x} cy={p.y} r="10" fill="transparent" />
              <circle cx={p.x} cy={p.y} r={isHovered ? 5 : 3} fill={color} stroke="#060911" strokeWidth="1.5" />
            </g>
          );
        })}
      </svg>
    </div>
  );
}

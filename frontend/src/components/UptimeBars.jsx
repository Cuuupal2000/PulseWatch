import React from 'react';

export default function UptimeBars({ bars = [], totalSlots = 30 }) {
  const padded = [];
  const missing = Math.max(0, totalSlots - bars.length);
  for (let i = 0; i < missing; i++) {
    padded.push({ empty: true, key: 'empty-' + i });
  }
  bars.slice(-totalSlots).forEach((b, idx) => {
    padded.push({ ...b, empty: false, key: 'bar-' + idx });
  });

  return (
    <div className="uptime-bars" role="img" aria-label="30-check uptime history">
      {padded.map((slot) => {
        if (slot.empty) {
          return <span key={slot.key} className="u-bar empty" title="No data yet" />;
        }
        const timeStr = slot.checkedAt ? new Date(slot.checkedAt).toLocaleTimeString() : '';
        const title = `${slot.status} · ${slot.latencyMs}ms${slot.httpStatusCode ? ` (HTTP ${slot.httpStatusCode})` : ''} · ${timeStr}`;
        return <span key={slot.key} className={`u-bar ${slot.status}`} title={title} />;
      })}
    </div>
  );
}

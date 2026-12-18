import React, { useEffect, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  CheckCircle2,
  Globe,
  Plus,
  RefreshCw,
  Trash2,
  Webhook
} from 'lucide-react';
import UptimeBars from './components/UptimeBars.jsx';
import LatencyChart from './components/LatencyChart.jsx';

export default function App() {
  const [view, setView] = useState('dashboard'); // dashboard | status
  const [monitors, setMonitors] = useState([]);
  const [incidents, setIncidents] = useState([]);
  const [webhooks, setWebhooks] = useState([]);
  const [publicStatus, setPublicStatus] = useState(null);

  const [selectedId, setSelectedId] = useState(null);
  const [checks, setChecks] = useState([]);
  const [checkingId, setCheckingId] = useState(null);
  const [showAdd, setShowAdd] = useState(false);

  const [form, setForm] = useState({
    name: '',
    url: '',
    expectedStatus: 200,
    degradedThresholdMs: 900,
    webhookUrl: ''
  });

  const loadAll = async () => {
    try {
      const [mRes, iRes, wRes, sRes] = await Promise.all([
        fetch('/api/v1/monitors'),
        fetch('/api/v1/incidents'),
        fetch('/api/v1/webhooks'),
        fetch('/api/v1/status')
      ]);
      if (mRes.ok) {
        const list = await mRes.json();
        setMonitors(list);
        setSelectedId((prev) => prev || (list[0]?.id ?? null));
      }
      if (iRes.ok) setIncidents(await iRes.json());
      if (wRes.ok) setWebhooks(await wRes.json());
      if (sRes.ok) setPublicStatus(await sRes.json());
    } catch {
      // Backend booting
    }
  };

  useEffect(() => {
    loadAll();
    const timer = setInterval(loadAll, 15000);
    return () => clearInterval(timer);
  }, []);

  useEffect(() => {
    if (!selectedId) return;
    fetch(`/api/v1/monitors/${selectedId}/checks`)
      .then((r) => (r.ok ? r.json() : []))
      .then(setChecks)
      .catch(() => {});
  }, [selectedId, monitors]);

  const triggerCheck = async (id, e) => {
    e?.stopPropagation();
    setCheckingId(id);
    try {
      await fetch(`/api/v1/monitors/${id}/check`, { method: 'POST' });
      await loadAll();
    } finally {
      setCheckingId(null);
    }
  };

  const removeMonitor = async (id, e) => {
    e?.stopPropagation();
    await fetch(`/api/v1/monitors/${id}`, { method: 'DELETE' });
    if (selectedId === id) setSelectedId(null);
    await loadAll();
  };

  const createMonitor = async (e) => {
    e.preventDefault();
    if (!form.name.trim() || !form.url.trim()) return;
    const res = await fetch('/api/v1/monitors', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        name: form.name.trim(),
        url: form.url.trim(),
        expectedStatus: Number(form.expectedStatus) || 200,
        degradedThresholdMs: Number(form.degradedThresholdMs) || 900,
        webhookUrl: form.webhookUrl.trim() || null
      })
    });
    if (res.ok) {
      const created = await res.json();
      setSelectedId(created.id);
      setForm({ name: '', url: '', expectedStatus: 200, degradedThresholdMs: 900, webhookUrl: '' });
      setShowAdd(false);
      await loadAll();
    }
  };

  const selectedMonitor = monitors.find((m) => m.id === selectedId) || monitors[0];
  const onlineCount = monitors.filter((m) => m.status === 'UP').length;
  const openIncidents = incidents.filter((i) => i.status === 'OPEN').length;
  const avgLatency = monitors.length
    ? Math.round(monitors.reduce((acc, m) => acc + (m.avgLatencyMs || 0), 0) / monitors.length)
    : 0;
  const avgUptime = publicStatus?.averageUptimePercent ?? 100;

  return (
    <div className="pw-app">
      <header className="pw-header">
        <div className="pw-brand">
          <span className="pw-pulse-dot" />
          <h1>PulseWatch</h1>
          <span className="muted-mono">UPTIME &amp; STATUS</span>
        </div>

        <nav className="pw-nav">
          <button
            type="button"
            className={`btn ${view === 'dashboard' ? 'tab-active' : ''}`}
            onClick={() => setView('dashboard')}
          >
            <Activity size={15} /> Ops Dashboard
          </button>
          <button
            type="button"
            className={`btn ${view === 'status' ? 'tab-active' : ''}`}
            onClick={() => setView('status')}
          >
            <Globe size={15} /> Public Status Page
          </button>
          <button type="button" className="btn primary" onClick={() => setShowAdd(true)}>
            <Plus size={15} /> Add Monitor
          </button>
        </nav>
      </header>

      {view === 'dashboard' ? (
        <>
          {/* KPI Summary */}
          <section className="kpi-grid">
            <div className="kpi-card">
              <div className="kpi-label">Overall Uptime</div>
              <div className="kpi-value" style={{ color: '#10b981' }}>{avgUptime.toFixed(2)}%</div>
            </div>
            <div className="kpi-card">
              <div className="kpi-label">Monitors Online</div>
              <div className="kpi-value">{onlineCount} / {monitors.length}</div>
            </div>
            <div className="kpi-card">
              <div className="kpi-label">Avg Latency</div>
              <div className="kpi-value">{avgLatency} ms</div>
            </div>
            <div className="kpi-card">
              <div className="kpi-label">Active Incidents</div>
              <div className="kpi-value" style={{ color: openIncidents > 0 ? '#f43f5e' : '#10b981' }}>
                {openIncidents}
              </div>
            </div>
          </section>

          {/* Status Cards with 30-Bar Uptime Strips */}
          <section className="monitors-grid">
            {monitors.map((m) => (
              <article
                key={m.id}
                className={`monitor-card ${selectedMonitor?.id === m.id ? 'selected' : ''}`}
                onClick={() => setSelectedId(m.id)}
              >
                <div className="mc-top">
                  <div>
                    <div className="mc-name">{m.name}</div>
                    <div className="mc-url">{m.url}</div>
                  </div>
                  <span className={`status-pill ${m.status}`}>
                    {m.status === 'UP' ? 'ONLINE' : m.status}
                  </span>
                </div>

                <UptimeBars bars={m.recentBars} />

                <div className="mc-footer">
                  <span>
                    {m.uptimePercent.toFixed(2)}% uptime · {m.lastLatencyMs != null ? `${m.lastLatencyMs}ms` : '--'}
                  </span>
                  <div style={{ display: 'flex', gap: 6 }}>
                    <button
                      type="button"
                      className="icon-btn"
                      onClick={(e) => triggerCheck(m.id, e)}
                      disabled={checkingId === m.id}
                    >
                      <RefreshCw size={12} /> {checkingId === m.id ? 'Pinging...' : 'Check'}
                    </button>
                    <button
                      type="button"
                      className="icon-btn"
                      onClick={(e) => removeMonitor(m.id, e)}
                      aria-label="Delete monitor"
                    >
                      <Trash2 size={12} />
                    </button>
                  </div>
                </div>
              </article>
            ))}
          </section>

          {/* Interactive Response-Time Latency Chart */}
          {selectedMonitor && (
            <section className="panel">
              <div className="panel-head">
                <h2>Response-Time Latency — {selectedMonitor.name}</h2>
                <span className="muted-mono">
                  Degraded threshold: {selectedMonitor.degradedThresholdMs}ms
                </span>
              </div>
              <LatencyChart checks={checks} thresholdMs={selectedMonitor.degradedThresholdMs} />
            </section>
          )}

          {/* Incidents + HMAC Alert Webhooks */}
          <section className="two-col">
            <div className="panel">
              <div className="panel-head">
                <h2 style={{ display: 'inline-flex', alignItems: 'center', gap: 7 }}>
                  <AlertTriangle size={16} color="#f59e0b" /> Incident History
                </h2>
                <span className="muted-mono">{incidents.length} total</span>
              </div>
              <div className="feed-list">
                {incidents.length === 0 ? (
                  <div className="muted-empty">No incidents recorded — all endpoints healthy.</div>
                ) : (
                  incidents.map((inc) => (
                    <div key={inc.id} className="feed-row">
                      <div className="feed-row-top">
                        <strong>{inc.monitorName}</strong>
                        <span className={`pill-mini ${inc.status === 'RESOLVED' ? 'UP' : inc.severity}`}>
                          {inc.status}
                        </span>
                      </div>
                      <div style={{ color: '#cbd5e1' }}>{inc.summary}</div>
                      <div className="muted-mono">
                        Started: {new Date(inc.startedAt).toLocaleString()}
                        {inc.resolvedAt ? ` · Resolved: ${new Date(inc.resolvedAt).toLocaleTimeString()}` : ''}
                      </div>
                    </div>
                  ))
                )}
              </div>
            </div>

            <div className="panel">
              <div className="panel-head">
                <h2 style={{ display: 'inline-flex', alignItems: 'center', gap: 7 }}>
                  <Webhook size={16} color="#38bdf8" /> Alert Webhooks (HMAC-SHA256)
                </h2>
                <span className="muted-mono">{webhooks.length} deliveries</span>
              </div>
              <div className="feed-list">
                {webhooks.length === 0 ? (
                  <div className="muted-empty">
                    Add a Webhook URL when creating a monitor to dispatch signed incident alerts.
                  </div>
                ) : (
                  webhooks.map((w) => (
                    <div key={w.id} className="feed-row">
                      <div className="feed-row-top">
                        <strong>{w.eventType}</strong>
                        <span className={`pill-mini ${w.deliveryStatus === 'DELIVERED' ? 'UP' : 'DOWN'}`}>
                          {w.deliveryStatus}{w.responseCode ? ` (${w.responseCode})` : ''}
                        </span>
                      </div>
                      <div className="muted-mono">{w.monitorName} → {w.webhookUrl}</div>
                      <div className="muted-mono" style={{ fontSize: '0.68rem' }}>
                        Sig: {w.hmacSignature.slice(0, 28)}...
                      </div>
                    </div>
                  ))
                )}
              </div>
            </div>
          </section>
        </>
      ) : (
        /* PUBLIC STATUS PAGE VIEW */
        <>
          <section className={`status-banner ${publicStatus?.overallStatus || 'ALL_OPERATIONAL'}`}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
              <CheckCircle2
                size={28}
                color={
                  publicStatus?.overallStatus === 'MAJOR_OUTAGE'
                    ? '#f43f5e'
                    : publicStatus?.overallStatus === 'PARTIAL_DEGRADATION'
                      ? '#f59e0b'
                      : '#10b981'
                }
              />
              <div>
                <h2 style={{ fontSize: '1.2rem' }}>
                  {publicStatus?.overallStatus === 'MAJOR_OUTAGE'
                    ? 'Major Service Outage Detected'
                    : publicStatus?.overallStatus === 'PARTIAL_DEGRADATION'
                      ? 'Partial System Degradation'
                      : 'All Systems Operational'}
                </h2>
                <p className="muted-mono" style={{ marginTop: 4 }}>
                  Average Uptime: {avgUptime.toFixed(2)}% · Auto-refreshes every 15s
                </p>
              </div>
            </div>
            <span className="muted-mono">
              Updated {publicStatus?.updatedAt ? new Date(publicStatus.updatedAt).toLocaleTimeString() : 'just now'}
            </span>
          </section>

          <section className="panel">
            <div className="panel-head">
              <h2>Monitored Services</h2>
              <span className="muted-mono">Last 30 health checks</span>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
              {monitors.map((m) => (
                <div key={m.id} style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                    <strong>{m.name}</strong>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                      <span className="muted-mono">{m.uptimePercent.toFixed(2)}%</span>
                      <span className={`status-pill ${m.status}`}>
                        {m.status === 'UP' ? 'Operational' : m.status}
                      </span>
                    </div>
                  </div>
                  <UptimeBars bars={m.recentBars} />
                </div>
              ))}
            </div>
          </section>

          <section className="panel">
            <div className="panel-head">
              <h2>Recent Incidents</h2>
            </div>
            {incidents.length === 0 ? (
              <div className="muted-empty">No recent incidents reported.</div>
            ) : (
              <div className="feed-list">
                {incidents.map((inc) => (
                  <div key={inc.id} className="feed-row">
                    <div className="feed-row-top">
                      <strong>{inc.monitorName}</strong>
                      <span className={`pill-mini ${inc.status === 'RESOLVED' ? 'UP' : inc.severity}`}>
                        {inc.status}
                      </span>
                    </div>
                    <div>{inc.summary}</div>
                    <div className="muted-mono">{new Date(inc.startedAt).toLocaleString()}</div>
                  </div>
                ))}
              </div>
            )}
          </section>
        </>
      )}

      {/* Add Monitor Modal */}
      {showAdd && (
        <div className="modal-bg" onClick={() => setShowAdd(false)}>
          <form className="modal-box" onClick={(e) => e.stopPropagation()} onSubmit={createMonitor}>
            <h3>Add Endpoint Monitor</h3>
            <div className="field">
              <label>Service Name</label>
              <input
                required
                placeholder="e.g. My Portfolio API"
                value={form.name}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
              />
            </div>
            <div className="field">
              <label>Target URL</label>
              <input
                required
                placeholder="https://example.com/health"
                value={form.url}
                onChange={(e) => setForm({ ...form, url: e.target.value })}
              />
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
              <div className="field">
                <label>Expected HTTP Status</label>
                <input
                  type="number"
                  value={form.expectedStatus}
                  onChange={(e) => setForm({ ...form, expectedStatus: e.target.value })}
                />
              </div>
              <div className="field">
                <label>Degraded Threshold (ms)</label>
                <input
                  type="number"
                  value={form.degradedThresholdMs}
                  onChange={(e) => setForm({ ...form, degradedThresholdMs: e.target.value })}
                />
              </div>
            </div>
            <div className="field">
              <label>Alert Webhook URL (Optional — signed with HMAC-SHA256)</label>
              <input
                placeholder="https://webhook.site/..."
                value={form.webhookUrl}
                onChange={(e) => setForm({ ...form, webhookUrl: e.target.value })}
              />
            </div>
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8, marginTop: 6 }}>
              <button type="button" className="btn" onClick={() => setShowAdd(false)}>Cancel</button>
              <button type="submit" className="btn primary">Create &amp; Ping</button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}

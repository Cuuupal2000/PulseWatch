import http from 'node:http';
import crypto from 'node:crypto';
import readline from 'node:readline';

const PORT = Number(process.env.DEMO_PORT || 4000);
const SECRET = process.env.PULSEWATCH_WEBHOOK_SECRET || 'pulsewatch-hmac-dev-secret-2026';
let mode = 'UP'; // UP | DEGRADED | DOWN

const server = http.createServer((req, res) => {
  if (req.url === '/health') {
    if (mode === 'UP') {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ status: 'ok', mode }));
    }
    if (mode === 'DEGRADED') {
      return setTimeout(() => {
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ status: 'slow', mode }));
      }, 950);
    }
    res.writeHead(500, { 'Content-Type': 'application/json' });
    return res.end(JSON.stringify({ error: 'Simulated database outage', mode }));
  }

  if (req.url?.startsWith('/_mode/') && req.method === 'POST') {
    const next = req.url.split('/').pop()?.toUpperCase();
    if (['UP', 'DEGRADED', 'DOWN'].includes(next)) {
      mode = next;
      console.log(`>> Mode set to: ${mode}`);
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ mode }));
    }
    res.writeHead(400);
    return res.end('Invalid mode');
  }

  if (req.url === '/webhook' && req.method === 'POST') {
    let body = '';
    req.on('data', (chunk) => (body += chunk));
    req.on('end', () => {
      const event = req.headers['x-pulsewatch-event'];
      const sig = req.headers['x-pulsewatch-signature'];
      const expected = 'sha256=' + crypto.createHmac('sha256', SECRET).update(body).digest('hex');
      const valid = sig === expected;

      console.log('\n================ WEBHOOK RECEIVED ================');
      console.log(`Event     : ${event}`);
      console.log(`Signature : ${valid ? 'VALID (HMAC-SHA256 verified)' : 'INVALID'}`);
      console.log(`Payload   : ${body}`);
      console.log('==================================================\n');

      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ received: true, valid }));
    });
    return;
  }

  res.writeHead(404);
  res.end('Not Found');
});

server.listen(PORT, () => {
  console.log(`Demo Mock Server running on http://localhost:${PORT}`);
  console.log(`  Target URL  : http://localhost:${PORT}/health`);
  console.log(`  Webhook URL : http://localhost:${PORT}/webhook`);
  console.log('\nPress [1] UP (200) | [2] DEGRADED (950ms) | [3] DOWN (500) | [Ctrl+C] Exit\n');
});

if (process.stdin.isTTY) {
  readline.emitKeypressEvents(process.stdin);
  process.stdin.setRawMode(true);
  process.stdin.on('keypress', (_, key) => {
    if (key.ctrl && key.name === 'c') process.exit();
    if (key.name === '1') { mode = 'UP'; console.log('>> Mode set to: UP (200 OK, fast)'); }
    if (key.name === '2') { mode = 'DEGRADED'; console.log('>> Mode set to: DEGRADED (200 OK, 950ms delay)'); }
    if (key.name === '3') { mode = 'DOWN'; console.log('>> Mode set to: DOWN (500 Internal Server Error)'); }
  });
}

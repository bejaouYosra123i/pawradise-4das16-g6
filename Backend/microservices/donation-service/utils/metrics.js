const mongoose = require('mongoose');

const startedAt = Date.now();
const requestCounts = new Map();
let totalDurationSec = 0;
let totalObservedRequests = 0;

function metricsMiddleware(req, res, next) {
  const start = process.hrtime.bigint();
  res.on('finish', () => {
    const durationSec = Number(process.hrtime.bigint() - start) / 1e9;
    const method = (req.method || 'GET').toUpperCase();
    const status = String(res.statusCode || 200);
    const key = `${method}|${status}`;
    requestCounts.set(key, (requestCounts.get(key) || 0) + 1);
    totalDurationSec += durationSec;
    totalObservedRequests += 1;
  });
  next();
}

function renderMetrics() {
  const mem = process.memoryUsage();
  const uptimeSec = (Date.now() - startedAt) / 1000;
  const mongoConnected = mongoose.connection?.readyState === 1 ? 1 : 0;

  const lines = [
    '# HELP donation_up 1 if donation-service is running.',
    '# TYPE donation_up gauge',
    'donation_up 1',
    '# HELP donation_mongo_connected 1 if MongoDB connection is ready.',
    '# TYPE donation_mongo_connected gauge',
    `donation_mongo_connected ${mongoConnected}`,
    '# HELP donation_process_uptime_seconds Process uptime in seconds.',
    '# TYPE donation_process_uptime_seconds gauge',
    `donation_process_uptime_seconds ${uptimeSec.toFixed(3)}`,
    '# HELP donation_nodejs_memory_rss_bytes Resident set size in bytes.',
    '# TYPE donation_nodejs_memory_rss_bytes gauge',
    `donation_nodejs_memory_rss_bytes ${mem.rss}`,
    '# HELP donation_nodejs_heap_used_bytes V8 heap used in bytes.',
    '# TYPE donation_nodejs_heap_used_bytes gauge',
    `donation_nodejs_heap_used_bytes ${mem.heapUsed}`,
    '# HELP donation_http_requests_total Total HTTP requests handled by method and status.',
    '# TYPE donation_http_requests_total counter',
  ];

  for (const [key, count] of requestCounts.entries()) {
    const [method, status] = key.split('|');
    lines.push(`donation_http_requests_total{method="${method}",status="${status}"} ${count}`);
  }

  lines.push(
    '# HELP donation_http_request_duration_seconds_sum Total HTTP request duration in seconds.',
    '# TYPE donation_http_request_duration_seconds_sum counter',
    `donation_http_request_duration_seconds_sum ${totalDurationSec.toFixed(6)}`,
    '# HELP donation_http_request_duration_seconds_count Total observed HTTP requests.',
    '# TYPE donation_http_request_duration_seconds_count counter',
    `donation_http_request_duration_seconds_count ${totalObservedRequests}`,
    '',
  );

  return lines.join('\n');
}

function registerMetrics(app) {
  app.get('/metrics', (req, res) => {
    res.set('Content-Type', 'text/plain; version=0.0.4; charset=utf-8');
    res.send(renderMetrics());
  });
}

module.exports = { metricsMiddleware, renderMetrics, registerMetrics };

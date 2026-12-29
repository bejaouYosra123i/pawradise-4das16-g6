const test = require('node:test');
const assert = require('node:assert/strict');
const { renderMetrics } = require('../utils/metrics');

test('renderMetrics exports valid Prometheus text exposition metrics', () => {
  const output = renderMetrics();
  assert.match(output, /# TYPE donation_up gauge/);
  assert.match(output, /donation_up 1/);
  assert.match(output, /# TYPE donation_mongo_connected gauge/);
  assert.match(output, /# TYPE donation_http_requests_total counter/);
  assert.match(output, /# TYPE donation_nodejs_memory_rss_bytes gauge/);
});

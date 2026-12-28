const GATEWAY_URL = process.env.GATEWAY_URL || 'http://localhost:8888';

async function fetchJson(path, options = {}) {
  const headers = { Accept: 'application/json' };
  if (options.authorization) {
    headers.Authorization = options.authorization;
  }

  const res = await fetch(`${GATEWAY_URL}${path}`, {
    signal: AbortSignal.timeout(options.timeoutMs || 4000),
    headers,
  });

  if (!res.ok) {
    const err = new Error(`HTTP ${res.status} on ${path}`);
    err.status = res.status;
    throw err;
  }
  return res.json();
}

module.exports = { fetchJson, GATEWAY_URL };

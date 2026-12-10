const GATEWAY_URL = process.env.GATEWAY_URL || 'http://localhost:8888';

async function fetchJson(path) {
  const res = await fetch(`${GATEWAY_URL}${path}`, {
    signal: AbortSignal.timeout(4000),
    headers: { Accept: 'application/json' },
  });
  if (!res.ok) {
    const err = new Error(`HTTP ${res.status} sur ${path}`);
    err.status = res.status;
    throw err;
  }
  return res.json();
}

module.exports = { fetchJson, GATEWAY_URL };

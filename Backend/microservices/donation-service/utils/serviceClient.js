const requestContext = require('./requestContext');

const GATEWAY_URL = process.env.GATEWAY_URL || 'http://localhost:8888';

async function fetchJson(path, options = {}) {
  // La Gateway exige un jeton : on transmet celui passé explicitement ou celui du contexte courant
  const authorization = options.authorization || requestContext.getStore()?.authorization;
  const res = await fetch(`${GATEWAY_URL}${path}`, {
    signal: AbortSignal.timeout(options.timeoutMs || 4000),
    headers: { Accept: 'application/json', ...(authorization && { Authorization: authorization }) },
  });

  if (!res.ok) {
    const err = new Error(`HTTP ${res.status} on ${path}`);
    err.status = res.status;
    throw err;
  }
  return res.json();
}

module.exports = { fetchJson, GATEWAY_URL };

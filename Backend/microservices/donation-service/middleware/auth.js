const crypto = require('node:crypto');

const DEFAULT_ISSUER_URI = 'http://localhost:8180/realms/pawradise';
const JWKS_CACHE_TTL_MS = 5 * 60 * 1000;

const jwksCache = new Map();

const ALG_TO_NODE = {
  RS256: 'RSA-SHA256',
  RS384: 'RSA-SHA384',
  RS512: 'RSA-SHA512',
  ES256: 'SHA256',
  ES384: 'SHA384',
  ES512: 'SHA512',
};

function getKeycloakConfig() {
  const issuerUri = (process.env.KEYCLOAK_ISSUER_URI || DEFAULT_ISSUER_URI).replace(/\/+$/, '');
  const jwkSetUri = (process.env.KEYCLOAK_JWK_SET_URI || `${issuerUri}/protocol/openid-connect/certs`).replace(/\/+$/, '');
  return { issuerUri, jwkSetUri };
}

function base64UrlDecode(segment) {
  return Buffer.from(segment, 'base64url');
}

function parseJwt(token) {
  if (typeof token !== 'string') {
    throw new Error('Missing token');
  }
  const parts = token.split('.');
  if (parts.length !== 3) {
    throw new Error('Malformed JWT');
  }
  const [headerB64, payloadB64, signatureB64] = parts;
  const header = JSON.parse(base64UrlDecode(headerB64).toString('utf8'));
  const payload = JSON.parse(base64UrlDecode(payloadB64).toString('utf8'));
  const signature = base64UrlDecode(signatureB64);
  const signingInput = `${headerB64}.${payloadB64}`;
  return { header, payload, signature, signingInput };
}

async function fetchJwksKeys(jwkSetUri, forceRefresh = false) {
  const now = Date.now();
  const cached = jwksCache.get(jwkSetUri);
  if (!forceRefresh && cached && now < cached.expiresAt) {
    return cached.keys;
  }

  const res = await fetch(jwkSetUri, {
    signal: AbortSignal.timeout(4000),
    headers: { Accept: 'application/json' },
  });
  if (!res.ok) {
    throw new Error(`Unable to fetch JWKS (HTTP ${res.status})`);
  }
  const data = await res.json();
  const keys = Array.isArray(data.keys) ? data.keys : [];
  jwksCache.set(jwkSetUri, { keys, expiresAt: now + JWKS_CACHE_TTL_MS });
  return keys;
}

function clearJwksCache() {
  jwksCache.clear();
}

function selectJwk(keys, header) {
  if (header.kid) {
    return keys.find((k) => k.kid === header.kid) || null;
  }
  return keys.find((k) => (k.use === 'sig' || !k.use) && (!k.alg || k.alg === header.alg)) || null;
}

function verifySignature(signingInput, signature, header, jwk) {
  const nodeAlg = ALG_TO_NODE[header.alg];
  if (!nodeAlg) {
    throw new Error(`Unsupported JWT algorithm: ${header.alg}`);
  }
  const publicKey = crypto.createPublicKey({ key: jwk, format: 'jwk' });
  const verifier = crypto.createVerify(nodeAlg);
  verifier.update(signingInput);
  verifier.end();
  const isEc = header.alg.startsWith('ES');
  const valid = isEc
    ? verifier.verify({ key: publicKey, dsaEncoding: 'ieee-p1363' }, signature)
    : verifier.verify(publicKey, signature);
  if (!valid) {
    throw new Error('Invalid JWT signature');
  }
}

async function verifyKeycloakJwt(token, options = {}) {
  const config = getKeycloakConfig();
  const issuerUri = (options.issuerUri || config.issuerUri).replace(/\/+$/, '');
  const jwkSetUri = (options.jwkSetUri || config.jwkSetUri).replace(/\/+$/, '');
  const nowSec = Math.floor(Date.now() / 1000);

  const { header, payload, signature, signingInput } = parseJwt(token);

  if (payload.iss !== issuerUri) {
    throw new Error(`Invalid issuer claim: expected ${issuerUri}`);
  }
  if (typeof payload.exp === 'number' && payload.exp <= nowSec) {
    throw new Error('JWT token expired');
  }
  if (typeof payload.nbf === 'number' && payload.nbf > nowSec) {
    throw new Error('JWT token not yet valid');
  }

  let keys = await fetchJwksKeys(jwkSetUri, false);
  let jwk = selectJwk(keys, header);
  if (!jwk && header.kid) {
    keys = await fetchJwksKeys(jwkSetUri, true);
    jwk = selectJwk(keys, header);
  }
  if (!jwk) {
    throw new Error('Matching JWK not found');
  }

  verifySignature(signingInput, signature, header, jwk);

  const roles = Array.isArray(payload.realm_access?.roles)
    ? payload.realm_access.roles.map(String)
    : [];

  return {
    sub: payload.sub || null,
    preferredUsername: payload.preferred_username || null,
    email: payload.email || null,
    iss: payload.iss,
    roles,
    claims: payload,
  };
}

function extractBearerToken(req) {
  const authHeader = req.headers?.authorization;
  if (typeof authHeader !== 'string' || !authHeader.startsWith('Bearer ')) {
    return null;
  }
  const token = authHeader.slice('Bearer '.length).trim();
  return token || null;
}

async function requireAuth(req, res, next) {
  const token = extractBearerToken(req);
  if (!token) {
    return res.status(401).json({ message: 'Unauthorized: missing Bearer token' });
  }
  try {
    req.user = await verifyKeycloakJwt(token);
    return next();
  } catch (err) {
    return res.status(401).json({ message: `Unauthorized: ${err.message}` });
  }
}

function requireRole(...allowedRoles) {
  return (req, res, next) => {
    if (!req.user) {
      return res.status(401).json({ message: 'Unauthorized: authentication required' });
    }
    const userRoles = Array.isArray(req.user.roles) ? req.user.roles : [];
    const authorized = allowedRoles.some((role) => userRoles.includes(role));
    if (!authorized) {
      return res.status(403).json({
        message: `Forbidden: requires role ${allowedRoles.join(' or ')}`,
      });
    }
    return next();
  };
}

function enforceDeleteAdmin(req, res, next) {
  if (req.method === 'DELETE') {
    return requireRole('ADMIN')(req, res, next);
  }
  return next();
}

module.exports = {
  getKeycloakConfig,
  verifyKeycloakJwt,
  requireAuth,
  requireRole,
  enforceDeleteAdmin,
  clearJwksCache,
};

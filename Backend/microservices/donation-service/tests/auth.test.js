const { describe, it, before, afterEach } = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const {
  requireAuth,
  requireRole,
  enforceDeleteAdmin,
  clearJwksCache,
} = require('../middleware/auth');

const ISSUER = 'http://localhost:8180/realms/pawradise';
const originalFetch = globalThis.fetch;

let privateKey;
let publicJwk;

before(() => {
  const pair = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 });
  privateKey = pair.privateKey;
  publicJwk = {
    ...pair.publicKey.export({ format: 'jwk' }),
    kid: 'test-kid-1',
    alg: 'RS256',
    use: 'sig',
  };
  process.env.KEYCLOAK_ISSUER_URI = ISSUER;
  process.env.KEYCLOAK_JWK_SET_URI = `${ISSUER}/protocol/openid-connect/certs`;
});

afterEach(() => {
  globalThis.fetch = originalFetch;
  clearJwksCache();
});

function signJwt(payloadOverrides = {}, headerOverrides = {}) {
  const now = Math.floor(Date.now() / 1000);
  const header = { alg: 'RS256', typ: 'JWT', kid: 'test-kid-1', ...headerOverrides };
  const payload = {
    sub: 'user-123',
    preferred_username: 'buyer1',
    iss: ISSUER,
    iat: now,
    exp: now + 300,
    realm_access: { roles: ['USER', 'BUYER'] },
    ...payloadOverrides,
  };
  const h = Buffer.from(JSON.stringify(header)).toString('base64url');
  const p = Buffer.from(JSON.stringify(payload)).toString('base64url');
  const signer = crypto.createSign('RSA-SHA256');
  signer.update(`${h}.${p}`);
  signer.end();
  const sig = signer.sign(privateKey).toString('base64url');
  return `${h}.${p}.${sig}`;
}

function mockJwks() {
  globalThis.fetch = async () => new Response(JSON.stringify({ keys: [publicJwk] }), {
    status: 200,
    headers: { 'content-type': 'application/json' },
  });
}

function mockRes() {
  return {
    statusCode: 200,
    body: null,
    status(code) { this.statusCode = code; return this; },
    json(payload) { this.body = payload; return this; },
  };
}

describe('Keycloak JWT middleware (donation-service)', () => {
  it('returns 401 when Authorization header is missing', async () => {
    const req = { headers: {} };
    const res = mockRes();
    let nextCalled = false;
    await requireAuth(req, res, () => { nextCalled = true; });
    assert.equal(nextCalled, false);
    assert.equal(res.statusCode, 401);
  });

  it('returns 401 when issuer (iss) claim does not match', async () => {
    mockJwks();
    const token = signJwt({ iss: 'http://evil-issuer/realms/pawradise' });
    const req = { headers: { authorization: `Bearer ${token}` } };
    const res = mockRes();
    let nextCalled = false;
    await requireAuth(req, res, () => { nextCalled = true; });
    assert.equal(nextCalled, false);
    assert.equal(res.statusCode, 401);
    assert.match(res.body.message, /issuer/i);
  });

  it('returns 401 when token is expired', async () => {
    mockJwks();
    const token = signJwt({ exp: Math.floor(Date.now() / 1000) - 60 });
    const req = { headers: { authorization: `Bearer ${token}` } };
    const res = mockRes();
    let nextCalled = false;
    await requireAuth(req, res, () => { nextCalled = true; });
    assert.equal(nextCalled, false);
    assert.equal(res.statusCode, 401);
    assert.match(res.body.message, /expired/i);
  });

  it('accepts valid BUYER token and extracts realm_access.roles', async () => {
    mockJwks();
    const token = signJwt({ realm_access: { roles: ['USER', 'BUYER'] } });
    const req = { headers: { authorization: `Bearer ${token}` } };
    const res = mockRes();
    let nextCalled = false;
    await requireAuth(req, res, () => { nextCalled = true; });
    assert.equal(nextCalled, true);
    assert.equal(req.user.preferredUsername, 'buyer1');
    assert.deepEqual(req.user.roles, ['USER', 'BUYER']);
  });

  it('returns 403 for DELETE with BUYER token and allows DELETE with ADMIN token', () => {
    const buyerReq = { method: 'DELETE', user: { roles: ['USER', 'BUYER'] } };
    const buyerRes = mockRes();
    let buyerNext = false;
    enforceDeleteAdmin(buyerReq, buyerRes, () => { buyerNext = true; });
    assert.equal(buyerNext, false);
    assert.equal(buyerRes.statusCode, 403);

    const adminReq = { method: 'DELETE', user: { roles: ['USER', 'ADMIN'] } };
    const adminRes = mockRes();
    let adminNext = false;
    enforceDeleteAdmin(adminReq, adminRes, () => { adminNext = true; });
    assert.equal(adminNext, true);
  });

  it('restricts campaign budget spend/refund to ADMIN or DONATION_SERVICE', () => {
    const guard = requireRole('ADMIN', 'DONATION_SERVICE');

    const buyerRes = mockRes();
    let buyerNext = false;
    guard({ user: { roles: ['BUYER'] } }, buyerRes, () => { buyerNext = true; });
    assert.equal(buyerNext, false);
    assert.equal(buyerRes.statusCode, 403);

    const serviceRes = mockRes();
    let serviceNext = false;
    guard({ user: { roles: ['DONATION_SERVICE'] } }, serviceRes, () => { serviceNext = true; });
    assert.equal(serviceNext, true);
  });
});

const test = require('node:test');
const assert = require('node:assert');
const express = require('express');
const { generateKeyPair, SignJWT } = require('jose');
const { createAuth } = require('../middleware/auth');
const problemDetails = require('../middleware/problemDetails');
const requestContext = require('../utils/requestContext');

const issuer = 'http://keycloak.test/realms/pawradise';

test('rôles, appels internes et Problem Details', async (t) => {
  const { publicKey, privateKey } = await generateKeyPair('RS256');
  const token = (roles, iss = issuer) => new SignJWT({ realm_access: { roles } })
    .setProtectedHeader({ alg: 'RS256' }).setIssuer(iss).setExpirationTime('5m').sign(privateKey);

  const app = express();
  app.use(express.json());
  app.use(problemDetails);
  app.use(createAuth({ issuer, keys: publicKey }));
  app.use((req, res) => res.json({ forwarded: Boolean(requestContext.getStore()?.authorization) }));
  const server = app.listen(0);
  t.after(() => server.close());

  const call = async (method, path, bearer) => {
    const res = await fetch(`http://localhost:${server.address().port}${path}`, {
      method, headers: bearer ? { Authorization: `Bearer ${bearer}` } : {},
    });
    return { status: res.status, type: res.headers.get('content-type'), body: await res.json() };
  };
  const user = await token(['USER']);
  const admin = await token(['ADMIN']);

  const anonymous = await call('GET', '/api/donations/donors');
  assert.equal(anonymous.status, 401);
  assert.match(anonymous.type, /problem\+json/);
  assert.equal((await call('GET', '/api/donations/donors', 'faux')).status, 401);
  assert.equal((await call('GET', '/api/donations/donors', await token(['ADMIN'], 'http://autre'))).status, 401);
  assert.equal((await call('GET', '/health')).status, 200);
  assert.equal((await call('POST', '/api/donations/campaigns/abc/spend')).status, 200);
  assert.equal((await call('POST', '/api/resources/requests')).status, 200);
  assert.equal((await call('DELETE', '/api/resources/requests/abc')).status, 401);
  assert.equal((await call('POST', '/api/donations/campaigns/abc/spend', user)).status, 403);
  assert.equal((await call('POST', '/api/donations/campaigns', user)).status, 403);
  assert.equal((await call('PUT', '/api/donations/abc', user)).status, 403);
  assert.equal((await call('POST', '/api/donations', user)).status, 200);
  assert.equal((await call('POST', '/api/donations/campaigns/', admin)).status, 200);
  assert.equal((await call('GET', '/api/donations', user)).body.forwarded, true);
});

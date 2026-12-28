const { describe, it, afterEach } = require('node:test');
const assert = require('node:assert/strict');
const { fetchJson } = require('../utils/serviceClient');
const errorHandler = require('../middleware/errorHandler');

const originalFetch = globalThis.fetch;

afterEach(() => {
  globalThis.fetch = originalFetch;
});

function mockRes() {
  const res = {
    statusCode: 200,
    body: null,
    status(code) { this.statusCode = code; return this; },
    json(payload) { this.body = payload; return this; },
  };
  return res;
}

describe('serviceClient.fetchJson', () => {
  it('forwards Authorization header and returns parsed JSON', async () => {
    let seenHeaders = null;
    let seenUrl = null;
    globalThis.fetch = async (url, init) => {
      seenUrl = url;
      seenHeaders = init.headers;
      return new Response(JSON.stringify([{ id: 1, disponible: true }]), {
        status: 200,
        headers: { 'content-type': 'application/json' },
      });
    };

    const data = await fetchJson('/adoption/api/annonces', { authorization: 'Bearer test-jwt' });
    assert.equal(data.length, 1);
    assert.ok(seenUrl.endsWith('/adoption/api/annonces'));
    assert.equal(seenHeaders.Authorization, 'Bearer test-jwt');
    assert.equal(seenHeaders.Accept, 'application/json');
  });

  it('propagates HTTP status code on non-OK responses', async () => {
    globalThis.fetch = async () => new Response('Unauthorized', { status: 401 });
    await assert.rejects(
      () => fetchJson('/marketplace/api/orders/campaign/abc'),
      (err) => err.status === 401 && err.message.includes('401'),
    );
  });
});

describe('errorHandler middleware', () => {
  it('maps Mongoose ValidationError to 400', () => {
    const res = mockRes();
    errorHandler({ name: 'ValidationError', errors: { amount: { path: 'amount', message: 'min 1' } } }, {}, res, () => {});
    assert.equal(res.statusCode, 400);
    assert.equal(res.body.errors[0].field, 'amount');
  });

  it('maps CastError to 400', () => {
    const res = mockRes();
    errorHandler({ name: 'CastError', path: '_id' }, {}, res, () => {});
    assert.equal(res.statusCode, 400);
  });

  it('maps Mongo duplicate key error (11000) to 409', () => {
    const res = mockRes();
    errorHandler({ code: 11000, keyValue: { receiptNumber: 'REC-1' } }, {}, res, () => {});
    assert.equal(res.statusCode, 409);
  });

  it('maps unknown errors to 500', () => {
    const res = mockRes();
    const prev = console.error;
    console.error = () => {};
    try {
      errorHandler(new Error('boom'), {}, res, () => {});
    } finally {
      console.error = prev;
    }
    assert.equal(res.statusCode, 500);
  });
});

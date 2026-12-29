const test = require('node:test');
const assert = require('node:assert');
const { hideDonorContacts, forcePendingRequest } = require('../middleware/privacy');

const user = { sub: 'u1', email: 'me@test.tn', roles: ['USER'] };
const donor = (email, userId) => ({ firstName: 'A', lastName: 'B', email, phone: '1', userId });

function send(req, body) {
  let sent;
  const res = { statusCode: 200, json: (b) => { sent = b; } };
  hideDonorContacts(req, res, () => {});
  res.json(body);
  return sent;
}

test('les contacts des autres donateurs sont masqués, même imbriqués', () => {
  const out = send({ user }, { items: [{ donorId: donor('x@test.tn') }, donor('me@test.tn'), donor('y@test.tn', 'u1')] });
  assert.equal(out.items[0].donorId.email, undefined);
  assert.equal(out.items[0].donorId.phone, undefined);
  assert.equal(out.items[1].email, 'me@test.tn');
  assert.equal(out.items[2].email, 'y@test.tn');
});

test('un administrateur voit les contacts', () => {
  assert.equal(send({ user: { sub: 'a', roles: ['ADMIN'] } }, donor('x@test.tn')).email, 'x@test.tn');
});

test('un USER ne peut pas créer une demande déjà approuvée', () => {
  const req = { method: 'POST', user, body: { status: 'APPROVED', decision: {}, note: 'n' } };
  forcePendingRequest(req, {}, () => {});
  assert.deepEqual(req.body, { note: 'n' });
});

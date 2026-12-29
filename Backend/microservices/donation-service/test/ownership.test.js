const test = require('node:test');
const assert = require('node:assert');
const Donor = require('../models/Donor');
const ResourceRequest = require('../models/ResourceRequest');
const { requireOwnDonor } = require('../middleware/privacy');
const { ADOPTION_RESOURCE_ID } = require('../utils/seed');

async function run(user, donor, t) {
  t.mock.method(Donor, 'findById', async () => donor);
  const result = { status: 200, passed: false };
  const res = { status(code) { result.status = code; return this; }, json() {} };
  await requireOwnDonor({ user, body: { donorId: 'd1' } }, res, () => { result.passed = true; });
  return result;
}

const user = { sub: 'u1', email: 'me@test.tn', roles: ['USER'] };

test('un USER ne donne pas au nom d\'un autre', async (t) => {
  assert.equal((await run(user, { userId: 'u2', email: 'x@test.tn' }, t)).status, 403);
});

test('un USER utilise son propre profil', async (t) => {
  assert.equal((await run(user, { userId: 'u1', email: 'x@test.tn' }, t)).passed, true);
});

test('la demande envoyée par Adoption est valide', async () => {
  await new ResourceRequest({
    requesterType: 'SHELTER',
    requesterId: '1',
    items: [{ resourceId: ADOPTION_RESOURCE_ID, quantity: 1 }],
    priority: 'NORMAL',
  }).validate();
});

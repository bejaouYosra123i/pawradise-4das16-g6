const test = require('node:test');
const assert = require('node:assert');
const express = require('express');
const Donation = require('../models/Donation');
const FundraisingCampaign = require('../models/FundraisingCampaign');
const donationsRouter = require('../routes/donations');

test('un don augmente le montant d\'une campagne active seulement', async (t) => {
  let campaign = { _id: 'c1', status: 'ACTIVE', endDate: new Date(Date.now() + 60000) };
  t.mock.method(FundraisingCampaign, 'findById', async () => campaign);
  const increment = t.mock.method(FundraisingCampaign, 'updateOne', async () => ({}));
  const create = t.mock.method(Donation, 'create', async (body) => body);

  const app = express();
  app.use(express.json());
  app.use('/api/donations', donationsRouter);
  const server = app.listen(0);
  t.after(() => server.close());
  const give = () => fetch(`http://localhost:${server.address().port}/api/donations`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ campaignId: 'c1', amount: 25, paymentStatus: 'FAILED' }),
  });

  assert.equal((await give()).status, 201);
  assert.equal(create.mock.calls[0].arguments[0].paymentStatus, 'COMPLETED');
  assert.deepEqual(increment.mock.calls[0].arguments[1], { $inc: { currentAmount: 25 } });

  campaign = { ...campaign, status: 'CANCELLED' };
  assert.equal((await give()).status, 409);
  campaign = null;
  assert.equal((await give()).status, 404);
  assert.equal(create.mock.callCount(), 1);
});

const express = require('express');
const Donation = require('../models/Donation');
const DonationReceipt = require('../models/DonationReceipt');

const router = express.Router();

// GET /api/donations/receipts/number/:receiptNumber -> lookup by receipt number
router.get('/number/:receiptNumber', async (req, res, next) => {
  try {
    const receipt = await DonationReceipt.findOne({ receiptNumber: req.params.receiptNumber })
      .populate('donationId');
    if (!receipt) {
      return res.status(404).json({ message: 'Reçu introuvable' });
    }
    res.json(receipt);
  } catch (e) {
    next(e);
  }
});

// POST /api/donations/receipts/generate/:donationId -> génération idempotente d'un reçu pour un don COMPLETED
router.post('/generate/:donationId', async (req, res, next) => {
  try {
    const donation = await Donation.findById(req.params.donationId);
    if (!donation) {
      return res.status(404).json({ message: 'Don introuvable' });
    }
    if (donation.paymentStatus !== 'COMPLETED') {
      return res.status(409).json({
        message: `Le reçu ne peut être généré que pour un don COMPLETED (statut actuel : ${donation.paymentStatus})`,
      });
    }

    const existing = await DonationReceipt.findOne({ donationId: donation._id });
    if (existing) {
      return res.status(200).json(existing);
    }

    const shortId = String(donation._id).slice(-6).toUpperCase();
    const receipt = await DonationReceipt.create({
      donationId: donation._id,
      campaignId: donation.campaignId ? String(donation.campaignId) : undefined,
      type: 'DONATION',
      receiptNumber: `REC-DON-${shortId}-${Date.now().toString().slice(-4)}`,
      amount: donation.amount,
      currency: donation.currency || 'TND',
      issuedAt: new Date(),
    });

    res.status(201).json(receipt);
  } catch (e) {
    next(e);
  }
});

module.exports = router;

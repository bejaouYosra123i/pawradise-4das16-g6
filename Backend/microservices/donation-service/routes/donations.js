const express = require('express');
const Donation = require('../models/Donation');
const FundraisingCampaign = require('../models/FundraisingCampaign');

const router = express.Router();

// Un don n'est accepté que sur une campagne active et non expirée ; il augmente le montant collecté.
router.post('/', async (req, res, next) => {
  try {
    const campaign = await FundraisingCampaign.findById(req.body?.campaignId);
    if (!campaign) {
      return res.status(404).json({ message: 'Campagne introuvable' });
    }
    if (campaign.status !== 'ACTIVE' || campaign.endDate < new Date()) {
      return res.status(409).json({ message: 'Cette campagne n\'accepte plus de dons' });
    }

    // Paiement simulé : le statut est fixé par le serveur, pas par le client
    const donation = await Donation.create({ ...req.body, paymentStatus: 'COMPLETED' });
    await FundraisingCampaign.updateOne({ _id: campaign._id }, { $inc: { currentAmount: donation.amount } });
    res.status(201).json(donation);
  } catch (e) {
    next(e);
  }
});

module.exports = router;

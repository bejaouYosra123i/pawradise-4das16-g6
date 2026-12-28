const express = require('express');
const FundraisingCampaign = require('../models/FundraisingCampaign');
const Donation = require('../models/Donation');
const DonationReceipt = require('../models/DonationReceipt');
const { fetchJson } = require('../utils/serviceClient');
const { requireRole } = require('../middleware/auth');

const router = express.Router();

// Sync 2 : GET /api/donations/campaigns/:id/report -> agrège Marketplace + Animal Rescue
router.get('/:id/report', async (req, res, next) => {
  try {
    const campaign = await FundraisingCampaign.findById(req.params.id);
    if (!campaign) {
      return res.status(404).json({ message: 'Campagne introuvable' });
    }

    const authOptions = { authorization: req.headers.authorization };
    const [ordersResult, missionsResult, donationsCount, receiptsCount] = await Promise.allSettled([
      fetchJson(`/marketplace/api/orders/campaign/${req.params.id}`, authOptions),
      fetchJson('/rescue/api/rescue/missions', authOptions),
      Donation.countDocuments({ campaignId: campaign._id }),
      DonationReceipt.countDocuments({ campaignId: String(campaign._id) }),
    ]);

    const orders = ordersResult.status === 'fulfilled' && Array.isArray(ordersResult.value)
      ? ordersResult.value
      : [];
    const totalOrdered = orders
      .filter((o) => o.status !== 'CANCELLED' && o.status !== 'REFUNDED')
      .reduce((sum, o) => sum + Number(o.totalAmount || 0), 0);

    const missions = missionsResult.status === 'fulfilled' && Array.isArray(missionsResult.value)
      ? missionsResult.value
      : [];
    const missionIdsFromOrders = new Set(orders.map((o) => o.rescueMissionId).filter(Boolean));
    const financedMissions = missionIdsFromOrders.size > 0
      ? missions.filter((m) => missionIdsFromOrders.has(m.id))
      : missions;

    const spent = campaign.spentAmount || 0;
    res.json({
      campaign: {
        id: campaign._id,
        title: campaign.title,
        status: campaign.status,
        goalAmount: campaign.goalAmount,
        currentAmount: campaign.currentAmount,
        spentAmount: spent,
        remainingBudget: campaign.currentAmount - spent,
        progressPercent: campaign.goalAmount > 0
          ? Math.round((campaign.currentAmount / campaign.goalAmount) * 100)
          : 0,
        donationsCount: donationsCount.status === 'fulfilled' ? donationsCount.value : 0,
        receiptsCount: receiptsCount.status === 'fulfilled' ? receiptsCount.value : 0,
      },
      marketplaceOrders: {
        available: ordersResult.status === 'fulfilled',
        count: orders.length,
        totalOrdered,
        orders,
      },
      rescueMissions: {
        available: missionsResult.status === 'fulfilled',
        count: financedMissions.length,
        activeCount: financedMissions.filter((m) => m.status !== 'COMPLETED').length,
        completedCount: financedMissions.filter((m) => m.status === 'COMPLETED').length,
        missions: financedMissions,
      },
    });
  } catch (e) {
    next(e);
  }
});

// Débit atomique du budget d'une campagne active (appelé par marketplace-service)
router.post('/:id/spend', requireRole('ADMIN', 'DONATION_SERVICE'), async (req, res, next) => {
  try {
    const amount = Number(req.body.amount);
    if (!Number.isFinite(amount) || amount <= 0) {
      return res.status(400).json({ message: 'Le montant à dépenser doit être supérieur à 0' });
    }

    const now = new Date();
    const updated = await FundraisingCampaign.findOneAndUpdate(
      {
        _id: req.params.id,
        status: 'ACTIVE',
        endDate: { $gte: now },
        $expr: { $gte: [{ $subtract: ['$currentAmount', '$spentAmount'] }, amount] },
      },
      { $inc: { spentAmount: amount } },
      { new: true }
    );

    if (!updated) {
      const existing = await FundraisingCampaign.findById(req.params.id);
      if (!existing) {
        return res.status(404).json({ message: 'Campagne introuvable' });
      }
      if (existing.status !== 'ACTIVE') {
        return res.status(409).json({ message: `La campagne n'est pas active (statut : ${existing.status})` });
      }
      if (existing.endDate < now) {
        return res.status(409).json({ message: 'La campagne est expirée' });
      }
      const remaining = existing.currentAmount - (existing.spentAmount || 0);
      return res.status(409).json({
        message: `Budget de campagne insuffisant (disponible : ${remaining}, demandé : ${amount})`,
      });
    }

    res.json({
      campaignId: updated._id,
      status: updated.status,
      currentAmount: updated.currentAmount,
      spentAmount: updated.spentAmount,
      remainingBudget: updated.currentAmount - updated.spentAmount,
    });
  } catch (e) {
    next(e);
  }
});

// Compensation / remboursement du budget en cas d'échec ou d'annulation de commande
router.post('/:id/refund', requireRole('ADMIN', 'DONATION_SERVICE'), async (req, res, next) => {
  try {
    const amount = Number(req.body.amount);
    if (!Number.isFinite(amount) || amount <= 0) {
      return res.status(400).json({ message: 'Le montant à rembourser doit être supérieur à 0' });
    }

    const updated = await FundraisingCampaign.findOneAndUpdate(
      {
        _id: req.params.id,
        spentAmount: { $gte: amount },
      },
      { $inc: { spentAmount: -amount } },
      { new: true }
    );

    if (!updated) {
      const existing = await FundraisingCampaign.findById(req.params.id);
      if (!existing) {
        return res.status(404).json({ message: 'Campagne introuvable' });
      }
      return res.status(409).json({ message: 'Montant remboursable supérieur au montant dépensé' });
    }

    res.json({
      campaignId: updated._id,
      status: updated.status,
      currentAmount: updated.currentAmount,
      spentAmount: updated.spentAmount,
      remainingBudget: updated.currentAmount - updated.spentAmount,
    });
  } catch (e) {
    next(e);
  }
});

module.exports = router;

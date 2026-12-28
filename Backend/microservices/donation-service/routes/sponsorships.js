const express = require('express');
const Sponsorship = require('../models/Sponsorship');
const { fetchJson } = require('../utils/serviceClient');

const router = express.Router();

// GET /api/donations/sponsorships/summary -> statistiques de parrainage
router.get('/summary', async (req, res, next) => {
  try {
    const [statusAgg, targetAgg] = await Promise.all([
      Sponsorship.aggregate([
        { $group: { _id: '$status', count: { $sum: 1 }, totalAmount: { $sum: '$amount' } } },
      ]),
      Sponsorship.aggregate([
        { $match: { status: 'ACTIVE' } },
        { $group: { _id: '$targetType', count: { $sum: 1 }, totalAmount: { $sum: '$amount' } } },
      ]),
    ]);

    const byStatus = { ACTIVE: 0, PAUSED: 0, ENDED: 0 };
    let totalCommittedAmount = 0;
    for (const row of statusAgg) {
      if (row._id in byStatus) byStatus[row._id] = row.count;
      if (row._id === 'ACTIVE') totalCommittedAmount += row.totalAmount;
    }

    const activeByTarget = { ANIMAL: 0, ORGANIZATION: 0 };
    for (const row of targetAgg) {
      if (row._id in activeByTarget) activeByTarget[row._id] = row.count;
    }

    res.json({
      total: byStatus.ACTIVE + byStatus.PAUSED + byStatus.ENDED,
      byStatus,
      activeByTarget,
      activeMonthlyAmount: totalCommittedAmount,
    });
  } catch (e) {
    next(e);
  }
});

// Sync 1 : POST /api/donations/sponsorships -> vérifie via Adoption que l'animal est disponible
router.post('/', async (req, res, next) => {
  try {
    if (req.body.targetType === 'ANIMAL' && req.body.animalId) {
      let annonces;
      try {
        annonces = await fetchJson('/adoption/api/annonces', {
          authorization: req.headers.authorization,
        });
      } catch (err) {
        if (err.status === 401 || err.status === 403) {
          return res.status(err.status).json({
            message: 'Authentification ou autorisation refusée par Adoption',
            detail: err.message,
          });
        }
        return res.status(503).json({
          message: 'Service Adoption temporairement indisponible pour vérifier la disponibilité',
          detail: err.message,
        });
      }

      const animalIdStr = String(req.body.animalId);
      const annonce = Array.isArray(annonces)
        ? annonces.find((a) => String(a.idAnimal) === animalIdStr || String(a.id) === animalIdStr)
        : null;

      if (!annonce) {
        return res.status(404).json({
          message: `Aucune annonce d'adoption trouvée pour l'animal ${animalIdStr}`,
        });
      }
      if (!annonce.disponible) {
        return res.status(409).json({
          message: `L'animal ${animalIdStr} n'est plus disponible pour un parrainage (déjà adopté ou clôturé)`,
        });
      }
    }

    const doc = await Sponsorship.create(req.body);
    res.status(201).json(doc);
  } catch (e) {
    next(e);
  }
});

async function transitionStatus(req, res, next, { allowedFrom, nextStatus, setEndDate = false }) {
  try {
    const sp = await Sponsorship.findById(req.params.id);
    if (!sp) {
      return res.status(404).json({ message: 'Sponsorship introuvable' });
    }
    if (!allowedFrom.includes(sp.status)) {
      return res.status(409).json({
        message: `Transition invalide depuis le statut ${sp.status} vers ${nextStatus}`,
      });
    }
    sp.status = nextStatus;
    if (setEndDate) sp.endDate = new Date();
    await sp.save();
    res.json(sp);
  } catch (e) {
    next(e);
  }
}

router.put('/:id/pause', (req, res, next) =>
  transitionStatus(req, res, next, { allowedFrom: ['ACTIVE'], nextStatus: 'PAUSED' }));

router.put('/:id/resume', (req, res, next) =>
  transitionStatus(req, res, next, { allowedFrom: ['PAUSED'], nextStatus: 'ACTIVE' }));

router.put('/:id/end', (req, res, next) =>
  transitionStatus(req, res, next, { allowedFrom: ['ACTIVE', 'PAUSED'], nextStatus: 'ENDED', setEndDate: true }));

module.exports = router;

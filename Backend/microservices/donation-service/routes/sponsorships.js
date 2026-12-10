const express = require('express');
const Sponsorship = require('../models/Sponsorship');
const { fetchJson } = require('../utils/serviceClient');

const router = express.Router();

// Sync 1 : POST /api/donations/sponsorships -> vérifie via Adoption que l'animal est disponible
router.post('/', async (req, res, next) => {
  try {
    if (req.body.targetType === 'ANIMAL' && req.body.animalId) {
      let annonces;
      try {
        annonces = await fetchJson('/adoption/api/annonces');
      } catch (err) {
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

module.exports = router;

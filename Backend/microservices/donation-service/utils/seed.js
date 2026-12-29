// Ressource à identifiant fixe, réservée par adoption-service après une adoption.
const ResourceCategory = require('../models/ResourceCategory');
const Resource = require('../models/Resource');

const CATEGORY_ID = '000000000000000000000001';
const ADOPTION_RESOURCE_ID = '000000000000000000000002';

async function seedAdoptionResource() {
  await ResourceCategory.updateOne(
    { _id: CATEGORY_ID },
    { $setOnInsert: { name: 'Fournitures Adoption' } },
    { upsert: true }
  );
  await Resource.updateOne(
    { _id: ADOPTION_RESOURCE_ID },
    { $setOnInsert: { name: 'Kit vaccination adoption', categoryId: CATEGORY_ID } },
    { upsert: true }
  );
}

module.exports = { seedAdoptionResource, ADOPTION_RESOURCE_ID };

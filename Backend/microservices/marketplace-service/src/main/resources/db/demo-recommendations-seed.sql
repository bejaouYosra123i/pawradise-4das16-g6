-- Pawradise Marketplace realistic demo seed for synchronous recommendations
-- Adds hypoallergenic & immune-care DOG products (no "poulet"/"chicken") so
-- GET /marketplace/api/products/recommendations/1?targetAnimal=DOG
-- showcases species matching, allergy filtering, overdue vaccine boost, and
-- chronic condition support live in the React UI (/boutique/recommandations).
-- Also restores product #7 to low stock (2/5) for the Seller low-stock alert.
--
-- Usage:
--   Get-Content -Raw -Encoding UTF8 Backend/microservices/marketplace-service/src/main/resources/db/demo-recommendations-seed.sql | docker exec -i marketplace-db psql -v ON_ERROR_STOP=1 -U marketplace -d marketplace_db

BEGIN;

INSERT INTO products (
    name, description, price, image_url, target_animal,
    stock_quantity, low_stock_threshold, category_id, seller_id,
    version, created_at, updated_at
)
SELECT
    'Omega-3 Skin & Immune Care Chews',
    'Daily veterinary-grade soft chews with omega-3 salmon oil, zinc, and vitamin E to support immune defense, sensitive skin recovery, and post-vaccination vitality for adult dogs. Grain-free and beef/salmon-based formula.',
    38.00,
    '/assets/marketplace/puppy-treats.jpg',
    'DOG',
    18,
    5,
    1,
    1,
    0,
    NOW(),
    NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM products WHERE name = 'Omega-3 Skin & Immune Care Chews'
);

INSERT INTO products (
    name, description, price, image_url, target_animal,
    stock_quantity, low_stock_threshold, category_id, seller_id,
    version, created_at, updated_at
)
SELECT
    'Sensitive Skin Salmon & Rice Dog Kibble 8kg',
    'Hypoallergenic complete dry food made with wild salmon and brown rice for dogs with sensitive skin or food intolerances. Gentle digestion, shiny coat, and balanced daily energy. 8kg resealable bag.',
    72.00,
    '/assets/marketplace/dog-kibble.jpg',
    'DOG',
    12,
    5,
    1,
    4,
    0,
    NOW(),
    NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM products WHERE name = 'Sensitive Skin Salmon & Rice Dog Kibble 8kg'
);

UPDATE products
SET stock_quantity = 2,
    low_stock_threshold = 5,
    updated_at = NOW()
WHERE id = 7 AND stock_quantity = 0;

COMMIT;

-- Pawradise Marketplace demo catalog update
-- Updates existing categories (1-2) and products (2-8) in place to preserve
-- foreign-key references from cart_items, order_items, and seller_notifications.
-- Images are served locally from Frontend/public/assets/marketplace/*.jpg
-- so the catalog works offline on both Vite (:5173) and Docker Nginx (:3000).
--
-- Usage:
--   docker exec -i marketplace-db psql -U marketplace -d marketplace_db < demo-catalog-update.sql

BEGIN;

UPDATE categories
SET name = 'Nutrition',
    description = 'Complete dry food, wet meals, and wholesome treats for dogs and cats'
WHERE id = 1;

UPDATE categories
SET name = 'Accessories',
    description = 'Everyday walking gear, collars, harnesses, and durable leashes'
WHERE id = 2;

UPDATE products
SET name = 'Premium Adult Dog Kibble 10kg',
    description = 'Balanced complete dry food formulated for adult dogs of all breeds. Rich in quality protein, omega-3 and omega-6 fatty acids, and essential vitamins to support digestion, energy, and a shiny coat. Resealable 10kg bag.',
    price = 59.90,
    image_url = '/assets/marketplace/dog-kibble.jpg',
    target_animal = 'DOG',
    stock_quantity = 17,
    low_stock_threshold = 5,
    category_id = 1,
    seller_id = 1,
    version = COALESCE(version, 0) + 1,
    updated_at = NOW()
WHERE id = 2;

UPDATE products
SET name = 'Grain-Free Salmon Cat Food 4kg',
    description = 'Hypoallergenic grain-free complete formula crafted with real salmon for indoor and active adult cats. Supports urinary health, gentle digestion, and lustrous fur with zero artificial colors or preservatives. 4kg bag.',
    price = 68.50,
    image_url = '/assets/marketplace/cat-food.jpg',
    target_animal = 'CAT',
    stock_quantity = 20,
    low_stock_threshold = 5,
    category_id = 1,
    seller_id = 1,
    version = COALESCE(version, 0) + 1,
    updated_at = NOW()
WHERE id = 3;

UPDATE products
SET name = 'Natural Chicken Dog Treats 226g',
    description = 'Oven-baked bone-shaped training biscuits made with natural chicken and simple wholesome ingredients. Crunchy texture helps reward good behavior during walks and training sessions. 8 oz (226g) resealable pouch.',
    price = 24.90,
    image_url = '/assets/marketplace/puppy-treats.jpg',
    target_animal = 'DOG',
    stock_quantity = 25,
    low_stock_threshold = 5,
    category_id = 1,
    seller_id = 4,
    version = COALESCE(version, 0) + 1,
    updated_at = NOW()
WHERE id = 4;

UPDATE products
SET name = 'Reflective Nylon Dog Leash 1.5m',
    description = 'Lightweight woven nylon leash featuring reflective stitching for safer evening walks. Equipped with a padded ergonomic handle and a sturdy brushed-metal swivel clasp for small to medium dogs.',
    price = 32.00,
    image_url = '/assets/marketplace/dog-leash.jpg',
    target_animal = 'DOG',
    stock_quantity = 14,
    low_stock_threshold = 5,
    category_id = 2,
    seller_id = 1,
    version = COALESCE(version, 0) + 1,
    updated_at = NOW()
WHERE id = 5;

UPDATE products
SET name = 'Heavy-Duty Reflective Dog Leash 2m',
    description = 'Extra-long 2m reinforced reflective nylon leash designed for larger dogs and open-space walks. Double-stitched high-visibility webbing with heavy-gauge metal clasp and comfortable grip.',
    price = 45.00,
    image_url = '/assets/marketplace/dog-leash.jpg',
    target_animal = 'DOG',
    stock_quantity = 9,
    low_stock_threshold = 5,
    category_id = 2,
    seller_id = 1,
    version = COALESCE(version, 0) + 1,
    updated_at = NOW()
WHERE id = 6;

UPDATE products
SET name = 'Ergonomic Adjustable Dog Harness',
    description = 'Breathable padded mesh harness that distributes pulling pressure evenly across the chest instead of the neck. Quick-release side buckles, four-point adjustment straps, and reinforced steel D-ring for secure daily control.',
    price = 49.00,
    image_url = '/assets/marketplace/dog-harness.jpg',
    target_animal = 'DOG',
    stock_quantity = 1,
    low_stock_threshold = 5,
    category_id = 2,
    seller_id = 1,
    version = COALESCE(version, 0) + 1,
    updated_at = NOW()
WHERE id = 7;

UPDATE products
SET name = 'Padded Leather Dog Collar',
    description = 'Classic cognac-brown full-grain leather collar lined with soft interior padding for all-day comfort. Finished with a matte brass buckle and a blank engravable round ID tag ring.',
    price = 29.50,
    image_url = '/assets/marketplace/dog-collar.jpg',
    target_animal = 'DOG',
    stock_quantity = 20,
    low_stock_threshold = 5,
    category_id = 2,
    seller_id = 4,
    version = COALESCE(version, 0) + 1,
    updated_at = NOW()
WHERE id = 8;

COMMIT;

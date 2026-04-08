USE `cargo_co`;

SELECT
    COUNT(*) AS active_products,
    SUM(CASE WHEN p.category_id IS NULL OR p.category_id = 0 THEN 1 ELSE 0 END) AS null_or_zero_category,
    SUM(CASE WHEN c.id IS NULL THEN 1 ELSE 0 END) AS invalid_category_ref
FROM product p
LEFT JOIN category c ON c.id = p.category_id AND c.deleted = 0
WHERE p.deleted = 0;

SELECT
    p.id,
    p.title,
    p.category_id,
    c.name AS category_name
FROM product p
LEFT JOIN category c ON c.id = p.category_id AND c.deleted = 0
WHERE p.deleted = 0
ORDER BY p.id DESC;

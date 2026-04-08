-- 历史商品状态与分类修复验证
-- 范围仅限老商品：id < 930001

USE `cargo_co`;

-- 1) 检查是否还有无效状态老商品
SELECT COUNT(*) AS remaining_old_status_zero
FROM product
WHERE id < 930001
  AND deleted = 0
  AND audit_status = 1
  AND product_status = 0;

-- 2) 查看老商品修复后的分类分布
SELECT
    p.category_id,
    c.name AS category_name,
    COUNT(*) AS product_count
FROM product p
LEFT JOIN category c ON c.id = p.category_id
WHERE p.id < 930001
  AND p.deleted = 0
GROUP BY p.category_id, c.name
ORDER BY product_count DESC, p.category_id;

-- 3) 按关键词抽样查看当前映射结果
SELECT
    p.id,
    p.title,
    p.category_id,
    c.name AS category_name,
    p.product_status,
    p.audit_status
FROM product p
LEFT JOIN category c ON c.id = p.category_id
WHERE p.id < 930001
  AND p.deleted = 0
  AND (
      p.title LIKE '%iPad%'
      OR p.title LIKE '%AirPods%'
      OR p.title LIKE '%WH-1000XM%'
      OR p.title LIKE '%无人机%'
      OR p.title LIKE '%键盘%'
      OR p.title LIKE '%CPA%'
      OR p.title LIKE '%考研英语%'
      OR p.title LIKE '%数据结构%'
      OR p.title LIKE '%羽绒服%'
      OR p.title LIKE '%Switch%'
      OR p.title LIKE '%电饭煲%'
      OR p.title LIKE '%净水器%'
      OR p.title LIKE '%书架%'
  )
ORDER BY p.id;

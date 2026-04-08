USE `cargo_co`;

SELECT
    p.title,
    p.category_id,
    c.name AS category_name,
    COUNT(*) AS cnt
FROM product p
LEFT JOIN category c ON c.id = p.category_id
WHERE p.id < 930001
  AND p.deleted = 0
  AND p.title IN (
      'CPA 教材加网课笔记',
      'iPad 手写笔记模板合集',
      'Switch 健身环大冒险 国行',
      'PS5 光驱版加双手柄加 3 款游戏',
      'Herman Miller Aeron 人体工学椅'
  )
GROUP BY p.title, p.category_id, c.name
ORDER BY p.title;

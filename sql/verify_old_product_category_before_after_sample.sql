-- historical product category before/after sample
-- scope: old products only (id < 930001)
-- before_category_id is reconstructed from the pre-fix historical title groups

USE `cargo_co`;

SELECT
    p.id,
    p.title,
    CASE
        WHEN p.title = '女生自用九成新 iPad Air 5' THEN 3
        WHEN p.title = '考研英语红宝书真题整套' THEN 7
        WHEN p.title = 'Cherry MX3.0S 机械键盘' THEN 6
        WHEN p.title = '大疆 Mini 3 无人机套装' THEN 5
        WHEN p.title = '宜家 KALLAX 书架 白色' THEN 7
        WHEN p.title = 'AirPods Pro 2 USB-C 版' THEN 4
        WHEN p.title = 'CPA 教材加网课笔记' THEN 7
        WHEN p.title = '小米净水器滤芯三只装全新' THEN 7
        WHEN p.title = '索尼 WH-1000XM5 头戴耳机' THEN 4
        WHEN p.title = '数据结构与算法分析（第三版）' THEN 7
        WHEN p.title = 'iPad 手写笔记模板合集' THEN 8
        WHEN p.title = '美的电饭煲 4L 智能预约' THEN 7
        WHEN p.title = '北面 1996 羽绒服 L 码' THEN 4
        WHEN p.title = 'Switch 健身环大冒险 国行' THEN 6
        WHEN p.title = 'PS5 光驱版加双手柄加 3 款游戏' THEN 6
        WHEN p.title = 'Lululemon Align 瑜伽裤 黑色 S 码' THEN 4
        WHEN p.title = '耐克 Air Max 270 男鞋 42 码' THEN 4
        WHEN p.title = '雅马哈 FG800 民谣吉他' THEN 5
        WHEN p.title = '戴森 V12 吸尘器' THEN 7
        WHEN p.title = 'Herman Miller Aeron 人体工学椅' THEN 7
        ELSE NULL
    END AS before_category_id,
    p.category_id AS after_category_id
FROM product p
WHERE p.id < 930001
  AND p.deleted = 0
  AND p.title IN (
      '女生自用九成新 iPad Air 5',
      '考研英语红宝书真题整套',
      'Cherry MX3.0S 机械键盘',
      '大疆 Mini 3 无人机套装',
      'AirPods Pro 2 USB-C 版',
      'CPA 教材加网课笔记',
      '索尼 WH-1000XM5 头戴耳机',
      '数据结构与算法分析（第三版）',
      'iPad 手写笔记模板合集',
      'Switch 健身环大冒险 国行',
      'PS5 光驱版加双手柄加 3 款游戏',
      '小米净水器滤芯三只装全新'
  )
ORDER BY p.id;

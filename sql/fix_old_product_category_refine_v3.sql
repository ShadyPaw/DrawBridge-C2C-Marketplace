-- historical product category refine v3
-- targeted semantic correction for old products only (id < 930001)

USE `cargo_co`;

START TRANSACTION;

-- CPA 教材更接近专业资格类专业书籍，而不是通用考试辅导
UPDATE product
SET category_id = 18
WHERE id < 930001
  AND deleted = 0
  AND title = 'CPA 教材加网课笔记';

-- iPad 手写模板更像数码配套内容，不应继续落在平板整机类
UPDATE product
SET category_id = 14
WHERE id < 930001
  AND deleted = 0
  AND title = 'iPad 手写笔记模板合集';

-- Switch / PS5 套装更接近数码娱乐设备，而不是运动户外
UPDATE product
SET category_id = 14
WHERE id < 930001
  AND deleted = 0
  AND title IN ('Switch 健身环大冒险 国行', 'PS5 光驱版加双手柄加 3 款游戏');

-- 人体工学椅比家电更接近日常生活用品
UPDATE product
SET category_id = 3
WHERE id < 930001
  AND deleted = 0
  AND title = 'Herman Miller Aeron 人体工学椅';

COMMIT;

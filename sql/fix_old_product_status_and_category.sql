-- 历史商品状态与分类修复
-- 范围仅限老商品：id < 930001
-- 不修改新演示商品，不修改 category 表

USE `cargo_co`;

START TRANSACTION;

-- 1) 修复老商品无效状态：前台仅识别 1=在售，2=下架，3=已售
UPDATE product
SET product_status = 1
WHERE id < 930001
  AND deleted = 0
  AND audit_status = 1
  AND product_status = 0;

-- 2) 按商品标题关键词修复老商品分类
-- 当前分类表：
-- 9=手机, 10=平板电脑, 12=耳机音箱, 13=相机摄影, 14=其他数码,
-- 15=教材课本, 16=考试辅导, 17=文学小说, 18=专业书籍,
-- 4=服装鞋包, 5=运动户外, 7=家居家电
UPDATE product
SET category_id = CASE
    WHEN title LIKE '%iPhone%' OR title LIKE '%荣耀%' OR title LIKE '%小米%' OR title LIKE '%手机%' THEN 9
    WHEN title LIKE '%iPad%' OR title LIKE '%MatePad%' OR title LIKE '%Pad%' OR title LIKE '%平板%' THEN 10
    WHEN title LIKE '%AirPods%' OR title LIKE '%WH-1000XM%' OR title LIKE '%耳机%' OR title LIKE '%音箱%' THEN 12
    WHEN title LIKE '%云台%' OR title LIKE '%拍立得%' OR title LIKE '%无人机%' OR title LIKE '%相机%' THEN 13
    WHEN title LIKE '%法考%' OR title LIKE '%教资%' OR title LIKE '%公务员%' OR title LIKE '%考研真题%' OR title LIKE '%考研英语%' OR title LIKE '%CPA%' THEN 16
    WHEN title LIKE '%数据结构%' OR title LIKE '%算法%' OR title LIKE '%计算机网络%' THEN 18
    WHEN title LIKE '%教材%' OR title LIKE '%高数%' OR title LIKE '%线代%' OR title LIKE '%物理%' THEN 15
    WHEN title LIKE '%小说%' OR title LIKE '%东野圭吾%' OR title LIKE '%余华%' THEN 17
    WHEN title LIKE '%键盘%' OR title LIKE '%扩展坞%' OR title LIKE '%鼠标%' OR title LIKE '%PS5%' THEN 14
    WHEN title LIKE '%健身环%' OR title LIKE '%羽毛球拍%' OR title LIKE '%瑜伽垫%' OR title LIKE '%吉他%' OR title LIKE '%Switch%' THEN 5
    WHEN title LIKE '%羽绒服%' OR title LIKE '%鞋%' OR title LIKE '%围巾%' OR title LIKE '%双肩包%' OR title LIKE '%男鞋%' OR title LIKE '%瑜伽裤%' THEN 4
    WHEN title LIKE '%电饭煲%' OR title LIKE '%净水器%' OR title LIKE '%吸尘器%' OR title LIKE '%小冰箱%' OR title LIKE '%书架%' OR title LIKE '%人体工学椅%' THEN 7
    ELSE category_id
END
WHERE id < 930001
  AND deleted = 0;

COMMIT;

-- normalize category for all non-deleted products v2
-- specific keywords must take precedence over generic brand words

USE `cargo_co`;

START TRANSACTION;

UPDATE product
SET category_id = CASE
    WHEN title = 'iPad 手写笔记模板合集' THEN 14
    WHEN title = 'Herman Miller Aeron 人体工学椅' THEN 3
    WHEN title LIKE '%CPA%' THEN 18
    WHEN title LIKE '%云台%' OR title LIKE '%拍立得%' OR title LIKE '%无人机%' OR title LIKE '%相机%' THEN 13
    WHEN title LIKE '%投影仪%' OR title LIKE '%键盘%' OR title LIKE '%扩展坞%' OR title LIKE '%鼠标%' OR title LIKE '%PS5%' OR title LIKE '%Switch%' OR title LIKE '%手环%' OR title LIKE '%显示器支架%' THEN 14
    WHEN title LIKE '%AirPods%' OR title LIKE '%WH-1000XM%' OR title LIKE '%耳机%' OR title LIKE '%音箱%' THEN 12
    WHEN title LIKE '%iPad%' OR title LIKE '%MatePad%' OR title LIKE '%Pad%' OR title LIKE '%平板%' THEN 10
    WHEN title LIKE '%MacBook%' OR title LIKE '%Air14%' OR title LIKE '%游戏本%' OR title LIKE '%笔记本%' THEN 11
    WHEN title LIKE '%iPhone%' OR title LIKE '%荣耀%' OR (title LIKE '%小米%' AND title LIKE '%13%') OR title LIKE '%手机%' THEN 9
    WHEN title LIKE '%法考%' OR title LIKE '%教资%' OR title LIKE '%教师资格%' OR title LIKE '%公务员%' OR title LIKE '%考研真题%' OR title LIKE '%考研英语%' THEN 16
    WHEN title LIKE '%数据结构%' OR title LIKE '%算法%' OR title LIKE '%计算机网络%' OR title LIKE '%民法学%' OR title LIKE '%建筑制图%' THEN 18
    WHEN title LIKE '%教材%' OR title LIKE '%高数%' OR title LIKE '%线代%' OR title LIKE '%物理%' THEN 15
    WHEN title LIKE '%小说%' OR title LIKE '%东野圭吾%' OR title LIKE '%余华%' THEN 17
    WHEN title LIKE '%画册%' OR title LIKE '%绘本%' OR title LIKE '%心理学%' THEN 19
    WHEN title LIKE '%电饭煲%' OR title LIKE '%净水器%' OR title LIKE '%吸尘器%' OR title LIKE '%小冰箱%' OR title LIKE '%书架%' OR title LIKE '%热水壶%' OR title LIKE '%烧水壶%' OR title LIKE '%台灯%' OR title LIKE '%风扇%' THEN 7
    WHEN title LIKE '%羽绒服%' OR title LIKE '%鞋%' OR title LIKE '%围巾%' OR title LIKE '%双肩包%' OR title LIKE '%男鞋%' OR title LIKE '%瑜伽裤%' THEN 4
    WHEN title LIKE '%健身环%' OR title LIKE '%羽毛球拍%' OR title LIKE '%瑜伽垫%' OR title LIKE '%吉他%' OR title LIKE '%露营%' THEN 5
    ELSE category_id
END
WHERE deleted = 0;

COMMIT;

-- demo real-asset patch: for UI/demo only, not for AI training
SET NAMES utf8mb4;
SET SQL_SAFE_UPDATES = 0;

-- keep only curated demo products visible on the public homepage
UPDATE product SET product_status = 0 WHERE id BETWEEN 1 AND 80;
UPDATE product SET product_status = 0 WHERE id BETWEEN 930019 AND 930057 AND id NOT IN (930019,930020,930021,930022,930023,930024,930025,930026,930027,930028);

-- update curated demo product titles and visibility
UPDATE product SET title = 'iPad 9 64G WiFi 平板电脑', description = '看网课够用，带保护壳。轻微使用，支持邮寄/自提均可。', audit_status = 1, product_status = 1 WHERE id = 930028;
UPDATE product SET title = '荣耀 Magic5 青色 12G+256G', description = '拍照好用，备用机出。轻微使用，支持邮寄/自提均可。', audit_status = 1, product_status = 1 WHERE id = 930027;
UPDATE product SET title = '小米 13 标准版 8G+256G', description = '成色很好，附原装充电器。几乎全新，支持邮寄/自提均可。', audit_status = 1, product_status = 1 WHERE id = 930026;
UPDATE product SET title = 'iPhone 13 128G 粉色国行', description = '屏幕无维修，电池健康尚可。轻微使用，支持邮寄/自提均可。', audit_status = 1, product_status = 1 WHERE id = 930025;
UPDATE product SET title = '乐高散件整理盒分格收纳盒', description = '分区好用，也适合收纳文具。轻微使用，支持自提/面交。', audit_status = 1, product_status = 1 WHERE id = 930024;
UPDATE product SET title = '手账材料大礼包贴纸胶带套装', description = '贴纸和胶带很多，适合新手。几乎全新，支持邮寄。', audit_status = 1, product_status = 1 WHERE id = 930023;
UPDATE product SET title = '动漫手办透明展示架防尘', description = '亚克力板完整，无裂痕。轻微使用，支持自提/面交。', audit_status = 1, product_status = 1 WHERE id = 930022;
UPDATE product SET title = '护眼桌面台灯宿舍书桌灯', description = '三挡亮度，学习很方便。几乎全新，支持邮寄/自提均可。', audit_status = 1, product_status = 1 WHERE id = 930021;
UPDATE product SET title = '电热水壶家用宿舍烧水壶', description = '加热快，内部干净。轻微使用，支持自提/面交。', audit_status = 1, product_status = 1 WHERE id = 930020;
UPDATE product SET title = '宿舍小冰箱冷藏静音小型', description = '制冷正常，毕业自提优先。明显使用，支持自提/面交。', audit_status = 1, product_status = 1 WHERE id = 930019;

-- replace demo user SVG avatars with real photo paths
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_01.jpg' WHERE id = 910001;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_02.jpg' WHERE id = 910002;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_03.jpg' WHERE id = 910003;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_04.jpg' WHERE id = 910004;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_05.jpg' WHERE id = 910005;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_06.jpg' WHERE id = 910006;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_07.jpg' WHERE id = 910007;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_08.jpg' WHERE id = 910008;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_09.jpg' WHERE id = 910009;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_10.jpg' WHERE id = 910010;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_01.jpg' WHERE id = 910011;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_02.jpg' WHERE id = 910012;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_03.jpg' WHERE id = 910013;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_04.jpg' WHERE id = 910014;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_05.jpg' WHERE id = 910015;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_06.jpg' WHERE id = 910016;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_07.jpg' WHERE id = 910017;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_08.jpg' WHERE id = 910018;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_09.jpg' WHERE id = 910019;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_10.jpg' WHERE id = 910020;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_01.jpg' WHERE id = 910021;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_02.jpg' WHERE id = 910022;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_03.jpg' WHERE id = 910023;
UPDATE user SET avatar = '/uploads/demo/avatar/avatar_04.jpg' WHERE id = 910024;

-- replace curated product images with downloaded real files
DELETE FROM product_image WHERE product_id = 930019;
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930019, '/uploads/demo/product/930019-cover.jpg', 1, 1, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930019, '/uploads/demo/product/930019-detail-1.jpg', 0, 2, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930019, '/uploads/demo/product/930019-detail-2.jpg', 0, 3, NOW());
DELETE FROM product_image WHERE product_id = 930020;
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930020, '/uploads/demo/product/930020-cover.jpg', 1, 1, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930020, '/uploads/demo/product/930020-detail-1.jpg', 0, 2, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930020, '/uploads/demo/product/930020-detail-2.jpg', 0, 3, NOW());
DELETE FROM product_image WHERE product_id = 930021;
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930021, '/uploads/demo/product/930021-cover.jpg', 1, 1, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930021, '/uploads/demo/product/930021-detail-1.jpg', 0, 2, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930021, '/uploads/demo/product/930021-detail-2.jpg', 0, 3, NOW());
DELETE FROM product_image WHERE product_id = 930022;
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930022, '/uploads/demo/product/930022-cover.jpg', 1, 1, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930022, '/uploads/demo/product/930022-detail-1.jpg', 0, 2, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930022, '/uploads/demo/product/930022-detail-2.jpg', 0, 3, NOW());
DELETE FROM product_image WHERE product_id = 930023;
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930023, '/uploads/demo/product/930023-cover.jpg', 1, 1, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930023, '/uploads/demo/product/930023-detail-1.jpg', 0, 2, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930023, '/uploads/demo/product/930023-detail-2.jpg', 0, 3, NOW());
DELETE FROM product_image WHERE product_id = 930024;
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930024, '/uploads/demo/product/930024-cover.jpg', 1, 1, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930024, '/uploads/demo/product/930024-detail-1.jpg', 0, 2, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930024, '/uploads/demo/product/930024-detail-2.jpg', 0, 3, NOW());
DELETE FROM product_image WHERE product_id = 930025;
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930025, '/uploads/demo/product/930025-cover.jpg', 1, 1, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930025, '/uploads/demo/product/930025-detail-1.jpg', 0, 2, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930025, '/uploads/demo/product/930025-detail-2.jpg', 0, 3, NOW());
DELETE FROM product_image WHERE product_id = 930026;
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930026, '/uploads/demo/product/930026-cover.jpg', 1, 1, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930026, '/uploads/demo/product/930026-detail-1.jpg', 0, 2, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930026, '/uploads/demo/product/930026-detail-2.jpg', 0, 3, NOW());
DELETE FROM product_image WHERE product_id = 930027;
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930027, '/uploads/demo/product/930027-cover.jpg', 1, 1, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930027, '/uploads/demo/product/930027-detail-1.jpg', 0, 2, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930027, '/uploads/demo/product/930027-detail-2.jpg', 0, 3, NOW());
DELETE FROM product_image WHERE product_id = 930028;
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930028, '/uploads/demo/product/930028-cover.jpg', 1, 1, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930028, '/uploads/demo/product/930028-detail-1.jpg', 0, 2, NOW());
INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES (930028, '/uploads/demo/product/930028-detail-2.jpg', 0, 3, NOW());

-- rebuild comments so every visible curated product has top-level comments and at least half have replies
DELETE FROM message WHERE product_id BETWEEN 930019 AND 930028;
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952001, 930019, 910001, 0, NULL, '还在吗，压缩机声音大不大？', 1, '2026-04-03 11:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952002, 930019, 910002, 0, NULL, '宿舍用会不会太重，方便搬吗？', 1, '2026-04-03 11:14:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952003, 930019, 910004, 952001, NULL, '还在，夜里运行声音不大。', 1, '2026-04-03 16:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952004, 930019, 910005, 952002, NULL, '一个人可以搬，宿舍换寝时抬过一次。', 1, '2026-04-03 16:17:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952005, 930020, 910007, 0, NULL, '壶内胆是不锈钢的吗？', 1, '2026-04-03 12:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952006, 930020, 910008, 0, NULL, '烧一壶水大概多久？', 1, '2026-04-03 12:14:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952007, 930020, 910009, 952005, NULL, '是 304 不锈钢内胆。', 1, '2026-04-03 12:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952008, 930020, 910011, 952006, NULL, '满壶差不多五六分钟。', 1, '2026-04-03 12:17:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952009, 930021, 910012, 0, NULL, '亮度够写作业吗？', 1, '2026-04-03 13:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952010, 930021, 910015, 0, NULL, '有几档调光？', 1, '2026-04-03 13:14:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952011, 930021, 910018, 952009, NULL, '够用，我之前晚自习就在宿舍桌上用。', 1, '2026-04-03 13:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952012, 930022, 910019, 0, NULL, '层板高度能调吗？', 1, '2026-04-03 14:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952013, 930022, 910021, 0, NULL, '有划痕吗？', 1, '2026-04-03 14:14:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952014, 930022, 910022, 952012, NULL, '层板可以自己调整，正面挺新。', 1, '2026-04-03 14:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952015, 930023, 910023, 0, NULL, '里面有和纸胶带吗？', 1, '2026-04-03 15:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952016, 930023, 910024, 0, NULL, '适合新手入坑吗？', 1, '2026-04-03 15:14:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952017, 930023, 910001, 952015, NULL, '有几卷基础款胶带，新手够用了。', 1, '2026-04-03 15:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952018, 930024, 910002, 0, NULL, '格子尺寸多大，能放小零件吗？', 1, '2026-04-03 10:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952019, 930024, 910004, 0, NULL, '盖子扣得紧吗？', 1, '2026-04-03 10:14:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952020, 930024, 910005, 952018, NULL, '能放小颗粒，带出门也不会乱。', 1, '2026-04-03 16:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952021, 930025, 910007, 0, NULL, '电池健康多少？', 1, '2026-04-03 11:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952022, 930025, 910008, 0, NULL, '屏幕有磕碰吗？', 1, '2026-04-03 11:14:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952023, 930025, 910009, 0, NULL, '支持小刀吗？', 1, '2026-04-03 11:28:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952024, 930025, 910011, 952021, NULL, '电池健康还不错，正常一天一充。', 1, '2026-04-03 12:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952025, 930025, 910012, 952022, NULL, '边框有轻微痕迹，屏幕没有裂。', 1, '2026-04-03 12:17:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952026, 930026, 910015, 0, NULL, '有原装充电器吗？', 1, '2026-04-03 12:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952027, 930026, 910018, 0, NULL, '拍照成像正常吗？', 1, '2026-04-03 12:14:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952028, 930026, 910019, 952026, NULL, '有原装充电器，镜头也没进灰。', 1, '2026-04-03 13:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952029, 930027, 910021, 0, NULL, '这台是几成新？', 1, '2026-04-03 13:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952030, 930027, 910022, 0, NULL, '支持同城自提吗？', 1, '2026-04-03 13:14:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952031, 930027, 910023, 952029, NULL, '整体九成新，可以同城当面验机。', 1, '2026-04-03 14:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952032, 930028, 910024, 0, NULL, '还有保修吗？', 1, '2026-04-03 14:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952033, 930028, 910001, 0, NULL, '配件齐吗？', 1, '2026-04-03 14:14:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952034, 930028, 910002, 0, NULL, '适合上课记笔记吗？', 1, '2026-04-03 14:28:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952035, 930028, 910004, 952032, NULL, '平时就是拿来上课记笔记和追剧。', 1, '2026-04-03 15:00:00', 0);
INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES (952036, 930028, 910005, 952033, NULL, '盒子和充电头都在。', 1, '2026-04-03 15:17:00', 0);

SET SQL_SAFE_UPDATES = 1;

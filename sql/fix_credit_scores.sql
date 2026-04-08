USE cargo_co;

-- 1. 强制截断：将所有超过 100 分的异常数据修正为 100 分
UPDATE user SET credit_score = 100 WHERE credit_score > 100;

-- 2. 统一等级修复：根据新的 60/91 阈值修复用户等级
-- 等级 3: 优信用 (91 - 100)
UPDATE user SET user_level = 3 WHERE credit_score > 90 AND credit_score <= 100;

-- 等级 2: 中信用 (60 - 90)
UPDATE user SET user_level = 2 WHERE credit_score >= 60 AND credit_score <= 90;

-- 等级 1: 低信用 (0 - 59)
UPDATE user SET user_level = 1 WHERE credit_score < 60;

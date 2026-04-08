-- enable transaction eligibility for normal real-name users
-- excludes dedicated risk demo accounts

USE `cargo_co`;

START TRANSACTION;

UPDATE `user`
SET
    create_time = CASE
        WHEN create_time > '2025-09-01 09:00:00' THEN '2025-09-01 09:00:00'
        ELSE create_time
    END,
    credit_score = CASE
        WHEN credit_score < 100 THEN 100
        ELSE credit_score
    END,
    user_level = CASE
        WHEN user_level < 2 THEN 2
        ELSE user_level
    END,
    status = 1
WHERE deleted = 0
  AND role = 0
  AND real_name IS NOT NULL
  AND TRIM(real_name) <> ''
  AND id_card IS NOT NULL
  AND TRIM(id_card) <> ''
  AND username NOT LIKE 'risk_demo_%'
  AND username <> 'bad_buyer';

COMMIT;

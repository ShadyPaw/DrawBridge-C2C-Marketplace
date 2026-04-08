USE `cargo_co`;

SELECT
    id,
    username,
    credit_score,
    user_level,
    status,
    create_time
FROM `user`
WHERE deleted = 0
  AND role = 0
  AND real_name IS NOT NULL
  AND TRIM(real_name) <> ''
  AND id_card IS NOT NULL
  AND TRIM(id_card) <> ''
  AND username NOT LIKE 'risk_demo_%'
  AND username <> 'bad_buyer'
ORDER BY id;

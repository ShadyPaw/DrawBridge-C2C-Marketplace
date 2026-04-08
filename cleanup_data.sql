USE cargo_co;
UPDATE user SET credit_score = 100, user_level = 3 WHERE credit_score > 100;
UPDATE user SET user_level = (CASE WHEN credit_score >= 91 THEN 3 WHEN credit_score >= 60 THEN 2 ELSE 1 END);
SELECT username, credit_score, user_level FROM user WHERE username IN ('user_demo_1', 'user_demo_5');

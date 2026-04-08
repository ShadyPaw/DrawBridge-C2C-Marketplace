USE cargo_co;
UPDATE user 
SET password = '$2a$10$3wm.L6TT//JUo0skaWkjY.fGBkXke2x9OSMcb20KgM0Rui4MRzoNK', 
    role = 1, 
    status = 1
WHERE username = 'admin';

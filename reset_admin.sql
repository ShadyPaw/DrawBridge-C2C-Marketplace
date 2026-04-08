UPDATE user 
SET password = '$2a$10$EixZaYVK1fsbw1ZfbX3OXePaWxn96p36PQm0g3hJMhfd6v7vNqZvK', 
    role = 1, 
    status = 1,
    nickname = '系统管理员'
WHERE username = 'admin';

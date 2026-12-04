-- Run once on the existing lease database before deploying this version.
-- Existing phone users and their data are retained. No phone binding without verification.
ALTER TABLE user_info
    ADD COLUMN username VARCHAR(32) NULL COMMENT '独立登录账号' AFTER phone,
    MODIFY COLUMN password VARCHAR(100) NULL COMMENT 'BCrypt密码哈希',
    ADD UNIQUE KEY uk_user_info_username (username);

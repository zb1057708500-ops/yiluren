-- ============================================================
-- 云端数据库初始化（TiDB Cloud / Aiven / 任意 MySQL 兼容服务）
-- 用法：在云数据库控制台的 SQL 编辑器里整段粘贴执行
-- 如果没有权限建库，把下面两行删掉，改用控制台默认库名（如 test），
-- 并在 Render 里把 DB_NAME 设成那个库名
-- ============================================================
CREATE DATABASE IF NOT EXISTS yiluren DEFAULT CHARACTER SET utf8mb4;
USE yiluren;
-- 引路人 · 自动初始化脚本（幂等，重复执行不会重复插入）
-- 由 Spring Boot 启动时自动执行，无需手动导入

CREATE TABLE IF NOT EXISTS sys_user (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  username    VARCHAR(30)  NOT NULL COMMENT '登录账号',
  nickname    VARCHAR(30)  NOT NULL COMMENT '昵称',
  password    VARCHAR(64)  NOT NULL COMMENT 'SHA-256(salt + 明文)',
  salt        VARCHAR(16)  NOT NULL COMMENT '盐',
  role        VARCHAR(16)  NOT NULL DEFAULT 'user' COMMENT 'user/admin',
  user_type   TINYINT      NOT NULL DEFAULT 1 COMMENT '0管理员 1失主 2拾获者',
  student_no  VARCHAR(20)           DEFAULT NULL COMMENT '学号',
  status      TINYINT      NOT NULL DEFAULT 0 COMMENT '0正常 1停用',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS biz_post (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  type         TINYINT      NOT NULL COMMENT '1失物 2招领',
  user_id      BIGINT       NOT NULL COMMENT '发布人',
  category     VARCHAR(20)  NOT NULL DEFAULT '其他',
  title        VARCHAR(60)  NOT NULL,
  description  TEXT,
  color        VARCHAR(20)           DEFAULT '',
  tags         VARCHAR(200)          DEFAULT '',
  lost_time    DATETIME              DEFAULT NULL,
  lost_place   VARCHAR(60)           DEFAULT '',
  secret_q     VARCHAR(100)          DEFAULT '',
  secret_hash  VARCHAR(64)           DEFAULT '',
  status       TINYINT      NOT NULL DEFAULT 0 COMMENT '0待匹配 1已匹配 2待认领 3已完成 4已关闭',
  match_count  INT          NOT NULL DEFAULT 0,
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_filter (status, type, category, lost_time),
  KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='失物招领信息表';

CREATE TABLE IF NOT EXISTS biz_match (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  post_id      BIGINT       NOT NULL,
  candidate_id BIGINT       NOT NULL,
  text_score   DECIMAL(6,4) NOT NULL DEFAULT 0,
  tag_score    DECIMAL(6,4) NOT NULL DEFAULT 0,
  ctx_score    DECIMAL(6,4) NOT NULL DEFAULT 0,
  score        DECIMAL(6,4) NOT NULL DEFAULT 0,
  reason       VARCHAR(200)          DEFAULT '',
  action       TINYINT      NOT NULL DEFAULT 0,
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_pair (post_id, candidate_id),
  KEY idx_score (post_id, score)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='匹配结果表';

CREATE TABLE IF NOT EXISTS biz_claim (
  id          BIGINT   NOT NULL AUTO_INCREMENT,
  post_id     BIGINT   NOT NULL,
  claimant_id BIGINT   NOT NULL,
  try_count   INT      NOT NULL DEFAULT 0,
  status      TINYINT  NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  finish_time DATETIME          DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_post (post_id),
  KEY idx_claimant (claimant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='认领记录表';

CREATE TABLE IF NOT EXISTS sys_notice (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  user_id     BIGINT       NOT NULL,
  type        VARCHAR(20)  NOT NULL DEFAULT 'system',
  content     VARCHAR(255) NOT NULL,
  is_read     TINYINT      NOT NULL DEFAULT 0,
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_user (user_id, is_read)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消息通知表';

-- ============ 演示数据（已存在则跳过） ============
INSERT IGNORE INTO sys_user (id, username, nickname, password, salt, role, user_type, student_no) VALUES
(1, 'admin',       '保卫处', '1e967d91cb592b1ddac4cc2e0e26c0cf9026880cc3c1967e95a80edadeae02e3', 'a1b2c3d4', 'admin', 0, 'A0001'),
(2, 'demo_loser',  '张同学', 'b64fa63baf55600d51df2a15c6b09dbc2040ae980fee93cd17ecbfee377c401e', 'e5f6a7b8', 'user',  1, '202511160204'),
(3, 'demo_finder', '李同学', '5cc89036d4b25a143f571b6fd8178131289354cb224b15849d649eb1392dc38a', 'c9d0e1f2', 'user',  2, '202511160205');

INSERT IGNORE INTO biz_post (id, type, user_id, category, title, description, color, tags, lost_time, lost_place, secret_q, secret_hash, status) VALUES
(1, 1, 2, '生活', '蓝色保温杯丢了', '深蓝色不锈钢保温杯，杯身有一张白色贴纸，在图书馆四楼自习区丢的', '深蓝', '保温杯,贴纸,不锈钢', '2026-11-20 15:30:00', '图书馆四楼', '杯盖内侧写了什么字', '11cd6aa1f3249ad29b6d51729285fc0aa184fe811d2254bfa585c00ef0823777', 0),
(2, 2, 3, '生活', '捡到一个深色水杯', '在图书馆四楼靠窗座位捡到，深蓝色保温杯，杯身有白色贴纸', '深蓝', '保温杯,贴纸,不锈钢', '2026-11-20 16:00:00', '图书馆四楼', '', '', 0),
(3, 1, 2, '生活', '黑色雨伞不见了', '黑色长柄雨伞，伞柄是木头的，可能落在二教 305', '黑色', '雨伞,长柄', '2026-11-22 10:00:00', '二教305', '伞柄上有几道划痕', '6fa8e7d9ca2eb95de7438bdeca53229cfe2f610b31aa196d782dcd362854a272', 0),
(4, 2, 3, '生活', '二教捡到一把伞', '二教 305 讲台旁捡到一把深色长柄雨伞，木质手柄', '深色', '雨伞,长柄,木质', '2026-11-22 12:00:00', '二教305', '', '', 0),
(5, 1, 2, '证件', '校园卡丢了', '校园卡，姓名王某某，卡套是透明的，可能在食堂二楼丢的', '透明', '校园卡,卡套', '2026-11-23 12:20:00', '食堂二楼', '卡套背面贴了什么贴纸', 'fd0d72906596392dc0ea3cf1e66dfd6f23502258287d4cbcf54614ce32e19aeb', 0),
(6, 2, 3, '证件', '食堂捡到一张校园卡', '食堂二楼餐盘回收处捡到一张校园卡，姓王，装在透明卡套里', '透明', '校园卡,卡套', '2026-11-23 12:40:00', '食堂二楼', '', '', 0),
(7, 1, 2, '电子', '耳机盒丢了', '白色蓝牙耳机盒，盒背面有一条划痕，图书馆三楼', '白色', '耳机,充电盒', '2026-11-19 09:00:00', '图书馆三楼', '耳机盒里还有几只耳塞', 'a85c8fddb743da7429404ee6c12e78bfa7168d5510e2594f264fc8197f99d9ac', 0),
(8, 2, 3, '电子', '图书馆捡到耳机盒', '图书馆三楼捡到一个白色耳机盒子，背面有划痕', '白色', '耳机,充电盒', '2026-11-19 11:30:00', '图书馆三楼', '', '', 0),
(9, 1, 2, '书籍', '高数教材丢了', '同济版高等数学上册，扉页写了名字，可能在一教 201', '绿色', '教材,高数', '2026-11-24 16:00:00', '一教201', '扉页写了几个字', '64a4d13a5174cf9dbfe83aba03f2be4beabf5b0beaa878643415c83e0ddb876f', 0),
(10, 2, 3, '书籍', '一教捡到一本书', '一教 201 捡到一本高等数学教材，绿色封面', '绿色', '教材,高数', '2026-11-24 18:00:00', '一教201', '', '', 0),
(11, 1, 2, '生活', '充电宝丢了', '白色充电宝，2 万毫安，上面贴了一张校徽贴纸，操场看台', '白色', '充电宝,校徽', '2026-11-25 19:00:00', '操场看台', '充电宝侧面写了什么', '8bd66cccb04b0ab76be6707f4f699511f92b738754410517165ee39922fb3436', 0),
(12, 1, 2, '生活', '钥匙串丢了', '一串钥匙，三把，挂着小熊挂件', '银色', '钥匙,挂件', '2026-11-26 07:50:00', '宿舍楼至食堂', '一共几把钥匙', '6fa8e7d9ca2eb95de7438bdeca53229cfe2f610b31aa196d782dcd362854a272', 0);

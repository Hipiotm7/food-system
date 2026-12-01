-- Grain Shield 一期 · 数据库建表脚本
-- MySQL 8.0 / utf8mb4；导入顺序：schema.sql → demo_data.sql
-- 字段命名规范：全链路 snake_case，列名 = openapi.yaml 字段 = 前端表单字段名，禁止改名
-- 口径统一（v1.1）：sys_user.role_code 与 openapi.yaml SysUser.role_code、MockStore、前端表单同名
-- 每张表标注功能包负责人，只改自己那几张表

CREATE DATABASE IF NOT EXISTS grain_shield DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE grain_shield;

SET NAMES utf8mb4;

-- ==================== P1 登录与权限 · 高兴 ====================
DROP TABLE IF EXISTS sys_role;
DROP TABLE IF EXISTS sys_user;

CREATE TABLE sys_user (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户 id',
  username    VARCHAR(64)  NOT NULL                COMMENT '登录账号',
  password    VARCHAR(128) NOT NULL                COMMENT '密码：SHA-256+固定盐；演示账号 123456 由 PasswordEncoder 兼容明文',
  real_name   VARCHAR(64)  DEFAULT NULL            COMMENT '姓名',
  role_code   VARCHAR(32)  NOT NULL DEFAULT 'keeper' COMMENT 'admin 管理员 / keeper 仓管员；与 openapi.yaml SysUser.role_code 同名',
  status      TINYINT      NOT NULL DEFAULT 1      COMMENT '1 启用 / 0 停用',
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_sys_user_username (username)
) ENGINE=InnoDB COMMENT='系统用户';

CREATE TABLE sys_role (
  role_id     BIGINT      NOT NULL AUTO_INCREMENT COMMENT '角色 id',
  role_code   VARCHAR(32) NOT NULL                COMMENT 'admin 管理员 / keeper 仓管员',
  role_name   VARCHAR(64) NOT NULL                COMMENT '角色名称',
  PRIMARY KEY (role_id),
  UNIQUE KEY uk_sys_role_code (role_code)
) ENGINE=InnoDB COMMENT='系统角色（仅两级）';

-- 一期仅两级角色，role_code 直接存于 sys_user，不另设关联表（避免与契约 SysUser 字段冲突）

-- ==================== P2 粮仓台账 · 范曦蓓 ====================
DROP TABLE IF EXISTS granary;
CREATE TABLE granary (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '粮仓 id',
  granary_code  VARCHAR(64)  NOT NULL                COMMENT '粮仓编号，全局唯一',
  name          VARCHAR(128) NOT NULL                COMMENT '粮仓名称',
  address       VARCHAR(255) DEFAULT NULL            COMMENT '地址',
  capacity      DECIMAL(12,2) DEFAULT NULL           COMMENT '仓容（吨）',
  keeper_id     BIGINT       DEFAULT NULL            COMMENT '关联 sys_user.id',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_granary_code (granary_code),
  KEY idx_granary_name (name)
) ENGINE=InnoDB COMMENT='粮仓台账';

-- 品种基础资料（老师必做：基础资料管理——管理员新增/查询/修改，供出入库下拉）
DROP TABLE IF EXISTS grain_type;
CREATE TABLE grain_type (
  id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '品种 id',
  grain_type_name VARCHAR(64) NOT NULL                COMMENT '品种名称，唯一',
  created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_grain_type_name (grain_type_name)
) ENGINE=InnoDB COMMENT='粮食品种基础资料';

-- ==================== P3 出入库与库存 · 阮宇翔 ====================
DROP TABLE IF EXISTS inventory;
DROP TABLE IF EXISTS outbound_order;
DROP TABLE IF EXISTS inbound_order;

CREATE TABLE inbound_order (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '入库单 id',
  order_no     VARCHAR(64)  NOT NULL                COMMENT '单据编号',
  granary_id   BIGINT       NOT NULL                COMMENT '粮仓 id',
  grain_type   VARCHAR(64)  NOT NULL                COMMENT '粮食品种',
  quantity     DECIMAL(12,2) NOT NULL               COMMENT '入库数量（吨）',
  operator_id  BIGINT       DEFAULT NULL            COMMENT '操作人 sys_user.id',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_inbound_order_no (order_no),
  KEY idx_inbound_granary (granary_id, created_at)
) ENGINE=InnoDB COMMENT='入库单';

CREATE TABLE outbound_order (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '出库单 id',
  order_no     VARCHAR(64)  NOT NULL                COMMENT '单据编号',
  granary_id   BIGINT       NOT NULL                COMMENT '粮仓 id',
  grain_type   VARCHAR(64)  NOT NULL                COMMENT '粮食品种',
  quantity     DECIMAL(12,2) NOT NULL               COMMENT '出库数量（吨）',
  operator_id  BIGINT       DEFAULT NULL            COMMENT '操作人 sys_user.id',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_outbound_order_no (order_no),
  KEY idx_outbound_granary (granary_id, created_at)
) ENGINE=InnoDB COMMENT='出库单';

CREATE TABLE inventory (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '库存 id',
  granary_id   BIGINT       NOT NULL                COMMENT '粮仓 id',
  grain_type   VARCHAR(64)  NOT NULL                COMMENT '粮食品种',
  quantity     DECIMAL(12,2) NOT NULL DEFAULT 0      COMMENT '当前库存（吨）',
  min_quantity DECIMAL(12,2) NOT NULL DEFAULT 0      COMMENT '最低库存阈值（管理员设置，低于则触发库存预警）',
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_inventory_granary_grain (granary_id, grain_type)
) ENGINE=InnoDB COMMENT='当前库存（入库加 / 出库扣，同一事务）';

-- ==================== P4 环境数据 · 柳萤 ====================
DROP TABLE IF EXISTS env_data;
CREATE TABLE env_data (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '记录 id',
  granary_id    BIGINT       NOT NULL                COMMENT '粮仓 id',
  temperature   DECIMAL(6,2) DEFAULT NULL           COMMENT '温度（℃）',
  humidity      DECIMAL(6,2) DEFAULT NULL           COMMENT '湿度（%RH）',
  pest_level    VARCHAR(16)  DEFAULT 'none'         COMMENT '虫害等级 none/low/medium/high',
  recorded_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
  PRIMARY KEY (id),
  KEY idx_env_granary_date (granary_id, recorded_at)
) ENGINE=InnoDB COMMENT='温湿度 / 虫害（一期手动录入，不做 IoT 自动采集）';

-- ==================== P5 首页看板与备份 · 王润泽 ====================
DROP TABLE IF EXISTS backup_log;
CREATE TABLE backup_log (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '日志 id',
  file_path    VARCHAR(255) NOT NULL                COMMENT '备份文件路径',
  size         BIGINT       DEFAULT 0               COMMENT '文件大小（字节）',
  operator_id  BIGINT       DEFAULT NULL            COMMENT '操作人 sys_user.id',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
) ENGINE=InnoDB COMMENT='备份记录';

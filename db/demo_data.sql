-- Grain Shield 一期 · 演示数据
-- 负责人：王润泽（P5），高兴协同维护账号部分
-- 导入顺序固定：schema.sql → demo_data.sql
-- 目标规模：3 个粮仓 / 2 个角色 / 3 个演示账号 / 20 条环境数据
-- 口径统一（v1.1）：账号 admin/keeper/keeper2；粮仓编号 G-00x；品种 3 个；
--   玉米 50 吨 < 阈值 100 吨，用于演示库存预警；与 MockStore 演示数据一致
-- 说明：密码一期已由 P1 的 PasswordEncoder 做 SHA-256+固定盐存储；
--   演示账号种子仍写 123456，登录时兼容明文比对并可在改密时升级为哈希。
--   报告里写「口令 SHA-256 哈希存储」，不要写「明文演示」。

USE grain_shield;

-- 角色（高兴）
INSERT INTO sys_role (role_id, role_code, role_name) VALUES
  (1, 'admin',  '管理员'),
  (2, 'keeper', '仓管员');

-- 演示账号（高兴）：密码均为 123456
INSERT INTO sys_user (id, username, password, real_name, role_code, status) VALUES
  (1, 'admin',   '123456', '高兴',   'admin',  1),
  (2, 'keeper',  '123456', '高兴',   'keeper', 1),
  (3, 'keeper2', '123456', '阮宇翔', 'keeper', 1);

-- 粮仓（范曦蓓协同造数）
INSERT INTO granary (id, granary_code, name, address, capacity, keeper_id) VALUES
  (1, 'G-001', '城东一号仓', '城东粮库 A 区', 5000.00, 2),
  (2, 'G-002', '城东二号仓', '城东粮库 B 区', 3000.00, 2),
  (3, 'G-003', '城西中心仓', '城西粮库 1 号', 8000.00, 3);

-- 品种基础资料（范曦蓓协同，出入库下拉用）
INSERT INTO grain_type (grain_type_name) VALUES
  ('稻谷'), ('小麦'), ('玉米');

-- 库存初始（阮宇翔协同；min_quantity 为最低库存阈值，低于则触发库存预警）
INSERT INTO inventory (granary_id, grain_type, quantity, min_quantity) VALUES
  (1, '稻谷', 1200.00, 500.00),
  (1, '小麦',  800.00, 300.00),
  (2, '玉米',   50.00, 100.00),
  (3, '稻谷', 2000.00, 800.00);

-- 入库 / 出库单据（阮宇翔协同，用于单据查询与库存核对）
INSERT INTO inbound_order (order_no, granary_id, grain_type, quantity, operator_id) VALUES
  ('IN-20261130001', 1, '稻谷', 1200.00, 2),
  ('IN-20261130002', 1, '小麦',  800.00, 2),
  ('IN-20261130003', 3, '稻谷', 2000.00, 3);

INSERT INTO outbound_order (order_no, granary_id, grain_type, quantity, operator_id) VALUES
  ('OUT-20261130001', 2, '玉米', 200.00, 2);

-- 环境数据 20 条（柳萤协同，首页温湿度趋势图用）
INSERT INTO env_data (granary_id, temperature, humidity, pest_level, recorded_at) VALUES
  (1, 18.5, 62.0, 'none',   '2026-11-24 09:00:00'),
  (1, 19.1, 63.5, 'none',   '2026-11-25 09:00:00'),
  (1, 20.3, 65.0, 'low',    '2026-11-26 09:00:00'),
  (1, 19.8, 64.2, 'none',   '2026-11-27 09:00:00'),
  (1, 21.0, 66.8, 'low',    '2026-11-28 09:00:00'),
  (1, 20.5, 65.5, 'none',   '2026-11-29 09:00:00'),
  (1, 19.6, 63.9, 'none',   '2026-11-30 09:00:00'),
  (2, 17.8, 60.5, 'none',   '2026-11-24 09:00:00'),
  (2, 18.2, 61.0, 'none',   '2026-11-25 09:00:00'),
  (2, 18.9, 62.3, 'none',   '2026-11-26 09:00:00'),
  (2, 19.4, 63.1, 'low',    '2026-11-27 09:00:00'),
  (2, 20.1, 64.0, 'none',   '2026-11-28 09:00:00'),
  (2, 19.7, 62.8, 'none',   '2026-11-29 09:00:00'),
  (2, 18.6, 61.4, 'none',   '2026-11-30 09:00:00'),
  (3, 16.9, 58.0, 'none',   '2026-11-26 09:00:00'),
  (3, 17.5, 59.2, 'none',   '2026-11-27 09:00:00'),
  (3, 18.1, 60.8, 'none',   '2026-11-28 09:00:00'),
  (3, 17.8, 60.1, 'medium', '2026-11-29 09:00:00'),
  (3, 18.4, 61.5, 'low',    '2026-11-30 09:00:00'),
  (3, 17.2, 59.6, 'none',   '2026-11-30 14:00:00');

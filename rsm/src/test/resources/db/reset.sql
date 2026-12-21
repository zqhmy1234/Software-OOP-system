-- 每个测试方法执行前重置业务数据，只保留最小主数据。
-- 密码与 mysql_init/02_seed.sql 相同（123456 的 BCrypt）。

DELETE FROM rsm_hidden_trouble_record;
DELETE FROM rsm_hidden_trouble;
DELETE FROM rsm_snapshot;
DELETE FROM rsm_patrol_item;
DELETE FROM rsm_unverified_risk;
DELETE FROM rsm_patrol_list;
DELETE FROM rsm_task;
DELETE FROM rsm_patrol_point;
DELETE FROM rsm_risk;
DELETE FROM rsm_user;

INSERT INTO rsm_user (id, username, password, nick_name, phone, role_code, status) VALUES
 (1, 'admin',      '$2a$10$fdQj76OHZ1RX2N2E1cHAMuhYuAQlK8.y7k9Z7LJ0g7CAkcb070Ajm', '系统管理员', '13800000001', 'ADMIN', 0),
 (2, 'safety',     '$2a$10$fdQj76OHZ1RX2N2E1cHAMuhYuAQlK8.y7k9Z7LJ0g7CAkcb070Ajm', '安全员',     '13800000002', 'SAFETY', 0),
 (3, 'supervisor', '$2a$10$fdQj76OHZ1RX2N2E1cHAMuhYuAQlK8.y7k9Z7LJ0g7CAkcb070Ajm', '隐患主管',   '13800000003', 'SUPERVISOR', 0),
 (4, 'worker',     '$2a$10$fdQj76OHZ1RX2N2E1cHAMuhYuAQlK8.y7k9Z7LJ0g7CAkcb070Ajm', '现场员工',   '13800000004', 'WORKER', 0);

INSERT INTO rsm_risk (id, risk_name, risk_type, supervisor, control_standard, position, risk_level, risk_describe,
                      status, del_flag, create_by) VALUES
 (1, '主井绞车提升作业', '作业风险', '王工', '提升前检查钢丝绳与制动', '主井井口', 'A', '钢丝绳断裂风险', 0, 0, 'admin'),
 (2, '采场顶板支护作业', '生产现场风险', '李主管', '敲帮问顶后架设支柱', '二号采区', 'B', '顶板离层风险', 0, 0, 'admin'),
 (3, '皮带维护作业', '设备风险', '赵师傅', '停机闭锁后维护', '主运输巷', 'D', '机械伤害风险', 0, 0, 'admin');

INSERT INTO rsm_patrol_point (id, patrol_name, patrol_desc, position, security_officer, risk_id, check_item,
                              qr_code, status, del_flag, create_by) VALUES
 (1, '主井井口平台', '检查钢丝绳', '主井井口', '王工', 1, '钢丝绳断丝是否超标', 'PT-A-1', 0, 0, 'admin'),
 (2, '主井绞车房', '检查限位', '主井井口', '王工', 1, '限位开关是否有效', 'PT-A-2', 0, 0, 'admin'),
 (3, '二号采区回风巷', '检查顶板', '二号采区', '李主管', 2, '顶板是否离层', 'PT-B-1', 0, 0, 'admin'),
 (4, '一号皮带机头', '检查防护罩', '主运输巷', '赵师傅', 3, '防护罩是否齐全', 'PT-D-1', 0, 0, 'admin');

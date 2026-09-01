-- ----------------------------
-- 厨房模块（ruoyi-kitchen）菜单 & 字典 SQL
-- 菜单结构：
--   社交社区(6)
--     ├── 举报与反馈(2000) [M目录]
--     │   ├── 举报处理(123) [C，已存在，需移动]
--     │   └── 反馈管理(2001) [C，kitchen/feedback/index]
--     │       └── 反馈回复(2003) [F按钮]
--     └── 社区用户管理(2002) [C，kitchen/user/index]
--         └── 用户封禁(2004) [F按钮]
-- 字典：feedback_type（反馈类型）
-- 说明：脚本可重复执行；admin角色自动拥有全部菜单
-- ----------------------------

-- ============== 字典类型 ==============
delete from sys_dict_type where dict_type = 'feedback_type';
insert into sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
values ('反馈类型', 'feedback_type', '0', 'admin', sysdate(), '反馈类型列表');

-- ============== 字典数据 ==============
delete from sys_dict_data where dict_type = 'feedback_type';
insert into sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark) values
(1, '功能异常', '1', 'feedback_type', '', 'danger',  'N', '0', 'admin', sysdate(), ''),
(2, '功能建议', '2', 'feedback_type', '', 'primary', 'N', '0', 'admin', sysdate(), ''),
(3, '体验问题', '3', 'feedback_type', '', 'warning', 'N', '0', 'admin', sysdate(), ''),
(4, '内容举报', '4', 'feedback_type', '', 'info',    'N', '0', 'admin', sysdate(), '');

-- ============== 菜单 ==============
delete from sys_menu where menu_id in (2000, 2001, 2002, 2003, 2004, 2005, 2006, 2007, 2008, 2009, 2010);

-- 父菜单：社交社区
set @communityId = (select menu_id from sys_menu where menu_name = '社交社区' limit 1);

-- 目录：举报与反馈（M，挂在社交社区下）
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
values (2000, '举报与反馈', @communityId, 5, 'feedback-report', '', '', 1, 0, 'M', '0', '0', '', 'service', 'admin', sysdate(), '举报与反馈目录');

-- 菜单：反馈管理（C，挂在举报与反馈下）
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
values (2001, '反馈管理', 2000, 2, 'feedback', 'kitchen/feedback/index', '', 1, 0, 'C', '0', '0', 'kitchen:feedback:list', 'message', 'admin', sysdate(), '反馈管理菜单');

-- 菜单：社区用户管理（C，挂在社交社区下，path=communityUser 避免与系统用户管理路由冲突）
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
values (2002, '社区用户管理', @communityId, 7, 'communityUser', 'kitchen/user/index', '', 1, 0, 'C', '0', '0', 'kitchen:user:list', 'peoples', 'admin', sysdate(), '社区用户管理菜单');

-- 按钮：反馈回复（F，挂在反馈管理下）
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
values (2003, '反馈回复', 2001, 1, '', '', '', 1, 0, 'F', '0', '0', 'kitchen:feedback:reply', '#', 'admin', sysdate(), '');

-- 按钮：用户封禁（F，挂在社区用户管理下）
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
values (2004, '用户封禁', 2002, 1, '', '', '', 1, 0, 'F', '0', '0', 'kitchen:user:ban', '#', 'admin', sysdate(), '');

-- ============== 已有菜单迁移 ==============
-- 举报处理(menuId=123)移到"举报与反馈"目录下
update sys_menu set parent_id = 2000, order_num = 1 where menu_id = 123;

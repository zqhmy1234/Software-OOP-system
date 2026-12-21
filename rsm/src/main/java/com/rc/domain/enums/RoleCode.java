package com.rc.domain.enums;

/**
 * MVP 的 4 个固定角色。权限串由 {@link #authorities()} 静态授予，
 * 不引入 sys_menu 表——菜单/按钮级 RBAC 在 MVP 明确砍掉。
 */
public enum RoleCode {

    /** 管理员：全部权限 */
    ADMIN("管理员"),
    /** 隐患主管：A 级作业审批、隐患审核/指派/复查 */
    SUPERVISOR("隐患主管"),
    /** 安全员：风险库、巡查点、作业填报、现场巡查 */
    SAFETY("安全员"),
    /** 现场员工：巡查、随手拍、整改反馈 */
    WORKER("现场员工");

    private final String label;

    RoleCode(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Spring Security 的角色名，如 ROLE_SAFETY。 */
    public String roleName() {
        return "ROLE_" + name();
    }

    /**
     * 该角色持有的权限串，沿用参考系统 {@code module:object:action} 的写法。
     *
     * <p>ADMIN 包含全部；其余按职责最小化。控制器用
     * {@code @PreAuthorize("hasAuthority('...')")} 校验。</p>
     */
    public String[] authorities() {
        return switch (this) {
            case ADMIN -> new String[]{
                    "risk:look", "risk:edit",
                    "point:look", "point:edit",
                    "task:look", "task:add", "task:audit",
                    "patrol:patrolRecord:look", "patrol:patrolRecord:record",
                    "trouble:look", "trouble:audit", "trouble:assign", "trouble:rectify", "trouble:review",
                    "snapshot:look", "snapshot:add", "snapshot:audit",
                    "dashboard:look", "file:upload"
            };
            case SUPERVISOR -> new String[]{
                    "risk:look", "point:look",
                    "task:look", "task:audit",
                    "patrol:patrolRecord:look",
                    "trouble:look", "trouble:audit", "trouble:assign", "trouble:review",
                    "snapshot:look", "snapshot:add", "snapshot:audit",
                    "dashboard:look", "file:upload"
            };
            case SAFETY -> new String[]{
                    "risk:look", "risk:edit",
                    "point:look", "point:edit",
                    "task:look", "task:add",
                    "patrol:patrolRecord:look", "patrol:patrolRecord:record",
                    "trouble:look", "trouble:rectify",
                    "snapshot:look", "snapshot:add",
                    "dashboard:look", "file:upload"
            };
            case WORKER -> new String[]{
                    "risk:look", "point:look",
                    "task:look", "task:add",
                    "patrol:patrolRecord:look", "patrol:patrolRecord:record",
                    "trouble:look", "trouble:rectify",
                    "snapshot:look", "snapshot:add",
                    "dashboard:look", "file:upload"
            };
        };
    }
}

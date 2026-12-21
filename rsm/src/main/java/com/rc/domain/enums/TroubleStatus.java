package com.rc.domain.enums;

/**
 * 隐患状态（BL-04）：0待审核 → 1待指派 → 2整改中 → 3待复查 → 4已闭环。
 */
public final class TroubleStatus {

    public static final int PENDING_AUDIT = 0;
    public static final int PENDING_ASSIGN = 1;
    public static final int RECTIFYING = 2;
    public static final int PENDING_REVIEW = 3;
    public static final int CLOSED = 4;

    public static final int CLOSE_TYPE_RECTIFIED = 1;
    public static final int CLOSE_TYPE_FALSE_ALARM = 2;

    private TroubleStatus() {
    }

    public static String label(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case PENDING_AUDIT -> "待审核";
            case PENDING_ASSIGN -> "待指派";
            case RECTIFYING -> "整改中";
            case PENDING_REVIEW -> "待复查";
            case CLOSED -> "已闭环";
            default -> "未知";
        };
    }
}

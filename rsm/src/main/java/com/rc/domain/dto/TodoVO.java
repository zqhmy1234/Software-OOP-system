package com.rc.domain.dto;

import lombok.Data;

/**
 * 我的今日待办。字段名沿用参考系统的 {@code TodoList}：
 * total / patrol / hidden_handle / snapshot_approval / task_approval。
 */
@Data
public class TodoVO {

    private long total;
    /** 今日未完成且待我处理的巡查清单 */
    private long patrol;
    /** 我负责整改、尚未闭环的隐患 */
    private long hiddenHandle;
    /** 待审核随手拍（主管/管理员才有） */
    private long snapshotApproval;
    /** 待审批作业（主管/管理员才有） */
    private long taskApproval;
}

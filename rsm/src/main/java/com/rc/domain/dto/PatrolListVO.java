package com.rc.domain.dto;

import com.rc.domain.entity.RsmPatrolList;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class PatrolListVO {

    private Long id;
    private String patrolListName;
    private Long taskId;
    private String taskName;
    private LocalDate listDate;
    private LocalDateTime deadline;
    private Integer checkedCount;
    private Integer hiddenTroubleCount;
    private Integer totalCount;
    private LocalDateTime finishTime;
    /** 0 未完成 1 已完成 2 已过期 */
    private Integer status;
    private Integer lateFlag;
    /** 当日未完成 → 前端标黄 */
    private Boolean highlight;
    private List<PatrolItemVO> items;

    public static PatrolListVO from(RsmPatrolList list) {
        PatrolListVO vo = new PatrolListVO();
        vo.setId(list.getId());
        vo.setPatrolListName(list.getPatrolListName());
        vo.setTaskId(list.getTaskId());
        vo.setListDate(list.getListDate());
        vo.setDeadline(list.getDeadline());
        vo.setCheckedCount(list.getCheckedCount());
        vo.setHiddenTroubleCount(list.getHiddenTroubleCount());
        vo.setFinishTime(list.getFinishTime());
        vo.setStatus(list.getStatus());
        vo.setLateFlag(list.getLateFlag());
        return vo;
    }
}

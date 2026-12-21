package com.rc.domain.dto;

import com.rc.domain.entity.RsmPatrolItem;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PatrolItemVO {

    private Long id;
    private Long patrolListId;
    private Long patrolPointId;
    private String pointName;
    private String position;
    private String checkItem;
    /** 0 未检查 2 未发现隐患 3 发现隐患 */
    private Integer status;
    private String imgPath;
    private String desc;
    private String photoMeta;
    private LocalDateTime checkTime;
    private String handlerName;
    private Long hiddenTroubleId;

    public static PatrolItemVO from(RsmPatrolItem item) {
        PatrolItemVO vo = new PatrolItemVO();
        vo.setId(item.getId());
        vo.setPatrolListId(item.getPatrolListId());
        vo.setPatrolPointId(item.getPatrolPointId());
        vo.setCheckItem(item.getCheckItem());
        vo.setStatus(item.getStatus());
        vo.setImgPath(item.getHandlerImg());
        vo.setDesc(item.getHandlerDesc());
        vo.setPhotoMeta(item.getPhotoMeta());
        vo.setCheckTime(item.getCheckTime());
        vo.setHandlerName(item.getHandlerName());
        vo.setHiddenTroubleId(item.getHiddenTroubleId());
        return vo;
    }
}

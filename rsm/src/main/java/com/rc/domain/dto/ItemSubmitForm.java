package com.rc.domain.dto;

import lombok.Data;

/**
 * 巡检项提交表单（BL-03）。
 *
 * <p>{@code status}：2 未发现隐患，3 发现隐患。每次提交必须带图片。</p>
 */
@Data
public class ItemSubmitForm {

    /** 离线批量同步时指定巡检项；单条提交用路径参数，可忽略 */
    private Long itemId;
    private Integer status;
    private String imgPath;
    private String desc;
    private PhotoMetaDTO meta;
    /** 离线同步幂等键；在线提交也建议带 */
    private String clientSubmitId;
}

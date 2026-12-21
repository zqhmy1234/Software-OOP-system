package com.rc.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 随手拍提交：拍照 + 定位 + 一句话（BL-05）。
 */
@Data
public class SnapshotSubmitForm {

    private String imgPath;
    private String desc;
    private String location;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private PhotoMetaDTO meta;
}

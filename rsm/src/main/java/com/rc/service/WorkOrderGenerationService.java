package com.rc.service;

import com.rc.domain.entity.RsmTask;

/**
 * 作业审批通过后的"生成"环节：待查项 → 当日巡查清单 → 巡检项。
 *
 * <p>这是参考系统缺失、MVP 必须有的一环（BL-02）。要求幂等：
 * 重复审批、重复点"补生成"都不能重复建单。</p>
 */
public interface WorkOrderGenerationService {

    /**
     * 为已通过审批的作业生成清单。已存在的部分会跳过，只补差量。
     *
     * @return 本次新建的巡检项数量
     */
    int generate(RsmTask task);
}

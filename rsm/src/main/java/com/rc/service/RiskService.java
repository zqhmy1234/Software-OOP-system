package com.rc.service;

import com.rc.common.Result;
import com.rc.domain.entity.RsmRisk;

public interface RiskService {

    Result page(long pageNumber, long pageSize, String keyword, String riskLevel);

    Result listAll();

    Result detail(Long id);

    Result create(RsmRisk risk);

    Result update(Long id, RsmRisk risk);

    Result delete(Long id);

    /** 供作业服务取等级，找不到抛 404。 */
    RsmRisk getRequired(Long id);
}

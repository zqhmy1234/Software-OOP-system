package com.rc.service;

import com.rc.common.Result;
import com.rc.domain.dto.PatrolPointVO;
import com.rc.domain.entity.RsmPatrolPoint;

import java.util.List;

public interface PatrolPointService {

    Result page(long pageNumber, long pageSize, Long riskId);

    Result detail(Long id);

    Result create(RsmPatrolPoint point);

    Result update(Long id, RsmPatrolPoint point);

    Result delete(Long id);

    /** 扫描二维码：按 qr_code 找巡查点。 */
    PatrolPointVO findByQrCode(String code);

    /** 风险下启用的巡查点，生成清单时用。 */
    List<RsmPatrolPoint> enabledPointsOfRisk(Long riskId);

    RsmPatrolPoint getRequired(Long id);

    /** 二维码内容（H5 扫码页地址）。 */
    String qrUrlOf(RsmPatrolPoint point);
}

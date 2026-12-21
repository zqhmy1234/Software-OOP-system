package com.rc.service.impl;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.dto.PatrolPointVO;
import com.rc.domain.entity.RsmPatrolPoint;
import com.rc.domain.entity.RsmRisk;
import com.rc.domain.entity.RsmUnverifiedRisk;
import com.rc.mapper.RsmPatrolPointMapper;
import com.rc.mapper.RsmRiskMapper;
import com.rc.mapper.RsmUnverifiedRiskMapper;
import com.rc.security.SecurityUtils;
import com.rc.service.PatrolPointService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 巡查点：挂在风险下；{@code qr_code} 是扫码入口，{@code qrUrl} 是二维码里编码的地址。
 */
@Service
public class PatrolPointServiceImpl implements PatrolPointService {

    private final RsmPatrolPointMapper pointMapper;
    private final RsmRiskMapper riskMapper;
    private final RsmUnverifiedRiskMapper unverifiedRiskMapper;
    private final Clock clock;
    private final String h5BaseUrl;

    public PatrolPointServiceImpl(RsmPatrolPointMapper pointMapper,
                                  RsmRiskMapper riskMapper,
                                  RsmUnverifiedRiskMapper unverifiedRiskMapper,
                                  Clock clock,
                                  @Value("${rsm.h5.base-url}") String h5BaseUrl) {
        this.pointMapper = pointMapper;
        this.riskMapper = riskMapper;
        this.unverifiedRiskMapper = unverifiedRiskMapper;
        this.clock = clock;
        this.h5BaseUrl = h5BaseUrl;
    }

    @Override
    public Result page(long pageNumber, long pageSize, Long riskId) {
        LambdaQueryWrapper<RsmPatrolPoint> query = new LambdaQueryWrapper<RsmPatrolPoint>()
                .eq(RsmPatrolPoint::getDelFlag, 0)
                .eq(riskId != null, RsmPatrolPoint::getRiskId, riskId)
                .orderByAsc(RsmPatrolPoint::getId);
        Page<RsmPatrolPoint> page = pointMapper.selectPage(new Page<>(pageNumber, pageSize), query);
        List<PatrolPointVO> records = page.getRecords().stream().map(this::toVO).toList();
        return Result.page(records, page.getTotal());
    }

    @Override
    public Result detail(Long id) {
        return Result.ok(toVO(getRequired(id)));
    }

    @Override
    public Result create(RsmPatrolPoint point) {
        validate(point);
        point.setId(null);
        point.setDelFlag(0);
        point.setCreateBy(SecurityUtils.requireUser().getUsername());
        point.setCreateTime(LocalDateTime.now(clock));
        point.setUpdateTime(LocalDateTime.now(clock));
        if (StrUtil.isBlank(point.getQrCode())) {
            point.setQrCode("PT-" + RandomUtil.randomStringUpper(8));
        }
        ensureQrUnique(point.getQrCode(), null);
        pointMapper.insert(point);
        return Result.ok(toVO(getRequired(point.getId())));
    }

    @Override
    public Result update(Long id, RsmPatrolPoint point) {
        RsmPatrolPoint existing = getRequired(id);
        validate(point);
        point.setId(existing.getId());
        point.setUpdateBy(SecurityUtils.requireUser().getUsername());
        point.setUpdateTime(LocalDateTime.now(clock));
        if (StrUtil.isBlank(point.getQrCode())) {
            point.setQrCode(existing.getQrCode());
        }
        ensureQrUnique(point.getQrCode(), id);
        pointMapper.updateById(point);
        return Result.ok(toVO(getRequired(id)));
    }

    @Override
    public Result delete(Long id) {
        getRequired(id);
        long used = unverifiedRiskMapper.selectCount(new LambdaQueryWrapper<RsmUnverifiedRisk>()
                .eq(RsmUnverifiedRisk::getPatrolPointId, id));
        if (used > 0) {
            throw BusinessException.conflict("该巡查点已被历史清单引用，不能删除");
        }
        RsmPatrolPoint logicDelete = new RsmPatrolPoint();
        logicDelete.setId(id);
        logicDelete.setDelFlag(1);
        pointMapper.updateById(logicDelete);
        return Result.ok();
    }

    @Override
    public PatrolPointVO findByQrCode(String code) {
        RsmPatrolPoint point = pointMapper.selectOne(new LambdaQueryWrapper<RsmPatrolPoint>()
                .eq(RsmPatrolPoint::getQrCode, code)
                .eq(RsmPatrolPoint::getDelFlag, 0)
                .last("limit 1"));
        if (point == null) {
            throw BusinessException.notFound("巡查点不存在，二维码可能已失效");
        }
        return toVO(point);
    }

    @Override
    public List<RsmPatrolPoint> enabledPointsOfRisk(Long riskId) {
        return pointMapper.selectList(new LambdaQueryWrapper<RsmPatrolPoint>()
                .eq(RsmPatrolPoint::getRiskId, riskId)
                .eq(RsmPatrolPoint::getStatus, 0)
                .eq(RsmPatrolPoint::getDelFlag, 0)
                .orderByAsc(RsmPatrolPoint::getId));
    }

    @Override
    public RsmPatrolPoint getRequired(Long id) {
        RsmPatrolPoint point = id == null ? null : pointMapper.selectById(id);
        if (point == null || (point.getDelFlag() != null && point.getDelFlag() == 1)) {
            throw BusinessException.notFound("巡查点不存在");
        }
        return point;
    }

    @Override
    public String qrUrlOf(RsmPatrolPoint point) {
        return h5BaseUrl + "/scan.html?code=" + point.getQrCode();
    }

    private PatrolPointVO toVO(RsmPatrolPoint point) {
        String riskName = null;
        if (point.getRiskId() != null) {
            RsmRisk risk = riskMapper.selectById(point.getRiskId());
            riskName = risk == null ? null : risk.getRiskName();
        }
        return PatrolPointVO.from(point, riskName, qrUrlOf(point));
    }

    private void ensureQrUnique(String qrCode, Long excludeId) {
        RsmPatrolPoint other = pointMapper.selectOne(new LambdaQueryWrapper<RsmPatrolPoint>()
                .eq(RsmPatrolPoint::getQrCode, qrCode)
                .ne(excludeId != null, RsmPatrolPoint::getId, excludeId)
                .last("limit 1"));
        if (other != null) {
            throw BusinessException.conflict("二维码编码已存在：" + qrCode);
        }
    }

    private void validate(RsmPatrolPoint point) {
        if (StrUtil.isBlank(point.getPatrolName())) {
            throw BusinessException.badRequest("巡查点名称不能为空");
        }
        if (point.getRiskId() != null && riskMapper.selectById(point.getRiskId()) == null) {
            throw BusinessException.badRequest("所属风险不存在");
        }
        if (point.getStatus() == null) {
            point.setStatus(0);
        }
    }
}

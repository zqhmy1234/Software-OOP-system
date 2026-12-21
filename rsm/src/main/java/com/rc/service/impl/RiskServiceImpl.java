package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.entity.RsmPatrolPoint;
import com.rc.domain.entity.RsmRisk;
import com.rc.domain.entity.RsmTask;
import com.rc.mapper.RsmPatrolPointMapper;
import com.rc.mapper.RsmRiskMapper;
import com.rc.mapper.RsmTaskMapper;
import com.rc.security.SecurityUtils;
import com.rc.service.RiskService;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * 风险库。作业必须从风险库选风险，所以这里只管主数据与引用保护。
 */
@Service
public class RiskServiceImpl implements RiskService {

    private static final Set<String> LEVELS = Set.of("A", "B", "C", "D");

    private final RsmRiskMapper riskMapper;
    private final RsmTaskMapper taskMapper;
    private final RsmPatrolPointMapper pointMapper;
    private final Clock clock;

    public RiskServiceImpl(RsmRiskMapper riskMapper, RsmTaskMapper taskMapper,
                           RsmPatrolPointMapper pointMapper, Clock clock) {
        this.riskMapper = riskMapper;
        this.taskMapper = taskMapper;
        this.pointMapper = pointMapper;
        this.clock = clock;
    }

    @Override
    public Result page(long pageNumber, long pageSize, String keyword, String riskLevel) {
        LambdaQueryWrapper<RsmRisk> query = new LambdaQueryWrapper<RsmRisk>()
                .eq(RsmRisk::getDelFlag, 0)
                .orderByDesc(RsmRisk::getId);
        if (StrUtil.isNotBlank(keyword)) {
            query.and(w -> w.like(RsmRisk::getRiskName, keyword).or().like(RsmRisk::getPosition, keyword));
        }
        if (StrUtil.isNotBlank(riskLevel)) {
            query.eq(RsmRisk::getRiskLevel, riskLevel);
        }
        Page<RsmRisk> page = riskMapper.selectPage(new Page<>(pageNumber, pageSize), query);
        return Result.page(page.getRecords(), page.getTotal());
    }

    @Override
    public Result listAll() {
        return Result.ok(riskMapper.selectList(new LambdaQueryWrapper<RsmRisk>()
                .eq(RsmRisk::getDelFlag, 0)
                .eq(RsmRisk::getStatus, 0)
                .orderByAsc(RsmRisk::getRiskLevel)));
    }

    @Override
    public Result detail(Long id) {
        return Result.ok(getRequired(id));
    }

    @Override
    public Result create(RsmRisk risk) {
        validate(risk);
        risk.setId(null);
        risk.setDelFlag(0);
        risk.setCreateBy(SecurityUtils.requireUser().getUsername());
        risk.setCreateTime(LocalDateTime.now(clock));
        risk.setUpdateTime(LocalDateTime.now(clock));
        riskMapper.insert(risk);
        return Result.ok(risk);
    }

    @Override
    public Result update(Long id, RsmRisk risk) {
        RsmRisk existing = getRequired(id);
        validate(risk);
        risk.setId(existing.getId());
        risk.setUpdateBy(SecurityUtils.requireUser().getUsername());
        risk.setUpdateTime(LocalDateTime.now(clock));
        riskMapper.updateById(risk);
        return Result.ok(getRequired(id));
    }

    @Override
    public Result delete(Long id) {
        getRequired(id);
        long taskCount = taskMapper.selectCount(new LambdaQueryWrapper<RsmTask>().eq(RsmTask::getRiskId, id));
        long pointCount = pointMapper.selectCount(new LambdaQueryWrapper<RsmPatrolPoint>()
                .eq(RsmPatrolPoint::getRiskId, id).eq(RsmPatrolPoint::getDelFlag, 0));
        if (taskCount > 0 || pointCount > 0) {
            throw BusinessException.conflict("该风险仍被作业或巡查点引用，不能删除");
        }
        RsmRisk logicDelete = new RsmRisk();
        logicDelete.setId(id);
        logicDelete.setDelFlag(1);
        riskMapper.updateById(logicDelete);
        return Result.ok();
    }

    @Override
    public RsmRisk getRequired(Long id) {
        RsmRisk risk = id == null ? null : riskMapper.selectById(id);
        if (risk == null || (risk.getDelFlag() != null && risk.getDelFlag() == 1)) {
            throw BusinessException.notFound("风险不存在");
        }
        return risk;
    }

    private void validate(RsmRisk risk) {
        if (StrUtil.isBlank(risk.getRiskName())) {
            throw BusinessException.badRequest("风险名称不能为空");
        }
        if (StrUtil.isBlank(risk.getRiskLevel()) || !LEVELS.contains(risk.getRiskLevel())) {
            throw BusinessException.badRequest("风险等级必须是 A/B/C/D");
        }
        if (risk.getStatus() == null) {
            risk.setStatus(0);
        }
    }
}

package com.rc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rc.common.BusinessException;
import com.rc.domain.entity.RsmPatrolItem;
import com.rc.domain.entity.RsmPatrolList;
import com.rc.domain.entity.RsmPatrolPoint;
import com.rc.domain.entity.RsmRisk;
import com.rc.domain.entity.RsmTask;
import com.rc.domain.entity.RsmUnverifiedRisk;
import com.rc.mapper.RsmPatrolItemMapper;
import com.rc.mapper.RsmPatrolListMapper;
import com.rc.mapper.RsmPatrolPointMapper;
import com.rc.mapper.RsmRiskMapper;
import com.rc.mapper.RsmTaskMapper;
import com.rc.mapper.RsmUnverifiedRiskMapper;
import com.rc.service.PatrolPointService;
import com.rc.service.WorkOrderGenerationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * 生成服务实现。
 *
 * <p>规则（见 mysql_init/01_schema.sql 顶部注释）：
 * 风险下每个启用巡查点生成一条待查项 → 该作业当日一条清单 → 每条待查项一条巡检项。
 * 全部用"先查后插 + 唯一键兜底"实现幂等。</p>
 */
@Slf4j
@Service
public class WorkOrderGenerationServiceImpl implements WorkOrderGenerationService {

    private final RsmTaskMapper taskMapper;
    private final RsmRiskMapper riskMapper;
    private final RsmUnverifiedRiskMapper unverifiedRiskMapper;
    private final RsmPatrolListMapper patrolListMapper;
    private final RsmPatrolItemMapper patrolItemMapper;
    private final PatrolPointService pointService;
    private final Clock clock;

    public WorkOrderGenerationServiceImpl(RsmTaskMapper taskMapper,
                                          RsmRiskMapper riskMapper,
                                          RsmUnverifiedRiskMapper unverifiedRiskMapper,
                                          RsmPatrolListMapper patrolListMapper,
                                          RsmPatrolItemMapper patrolItemMapper,
                                          PatrolPointService pointService,
                                          Clock clock) {
        this.taskMapper = taskMapper;
        this.riskMapper = riskMapper;
        this.unverifiedRiskMapper = unverifiedRiskMapper;
        this.patrolListMapper = patrolListMapper;
        this.patrolItemMapper = patrolItemMapper;
        this.pointService = pointService;
        this.clock = clock;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int generate(RsmTask task) {
        if (task == null || task.getId() == null) {
            throw BusinessException.badRequest("作业不存在");
        }
        if (task.getApprovalStatus() == null || task.getApprovalStatus() != 1) {
            throw BusinessException.conflict("作业尚未审批通过，不能生成清单");
        }
        List<RsmPatrolPoint> points = pointService.enabledPointsOfRisk(task.getRiskId());
        if (points.isEmpty()) {
            // 生成前置不满足：调用方（审批）会因此回滚
            throw BusinessException.conflict("该风险未关联启用的巡查点，无法生成清单");
        }
        RsmRisk risk = riskMapper.selectById(task.getRiskId());
        if (risk == null) {
            throw BusinessException.badRequest("作业关联的风险不存在");
        }
        LocalDate listDate = task.getTaskDate() != null ? task.getTaskDate() : LocalDate.now(clock);

        RsmPatrolList list = ensureList(task, listDate);

        int created = 0;
        for (RsmPatrolPoint point : points) {
            RsmUnverifiedRisk unverified = ensureUnverifiedRisk(task, risk, point, list);
            created += ensurePatrolItem(list, point, unverified, task);
        }

        // 清单内的巡检项总数与已查数量在这里对齐，避免计数漂移
        syncListCounters(list.getId());

        RsmTask touch = new RsmTask();
        touch.setId(task.getId());
        touch.setGeneratedTime(LocalDateTime.now(clock));
        taskMapper.updateById(touch);
        return created;
    }

    private RsmPatrolList ensureList(RsmTask task, LocalDate listDate) {
        RsmPatrolList existing = patrolListMapper.selectOne(new LambdaQueryWrapper<RsmPatrolList>()
                .eq(RsmPatrolList::getTaskId, task.getId())
                .eq(RsmPatrolList::getListDate, listDate)
                .last("limit 1"));
        if (existing != null) {
            return existing;
        }
        RsmPatrolList list = new RsmPatrolList();
        list.setPatrolListName(task.getTaskName() + " 巡查清单");
        list.setPatrolListDesc("由作业「" + task.getTaskName() + "」自动生成");
        list.setTaskId(task.getId());
        list.setClassify(0);
        list.setPrincipalId(task.getReviewerId());
        list.setPrincipalName(task.getMandateHolder());
        list.setListDate(listDate);
        list.setStartTime(task.getStartTime());
        list.setEndTime(task.getEndTime());
        list.setDeadline(listDate.atTime(LocalTime.of(23, 59, 59)));
        list.setCheckedCount(0);
        list.setHiddenTroubleCount(0);
        list.setStatus(0);
        list.setLateFlag(0);
        list.setDelFlag(0);
        list.setCreateBy(task.getCreateBy());
        list.setCreateTime(LocalDateTime.now(clock));
        list.setUpdateTime(LocalDateTime.now(clock));
        try {
            patrolListMapper.insert(list);
            return list;
        } catch (DuplicateKeyException e) {
            // 并发下另一个请求刚插入：重查即可
            return patrolListMapper.selectOne(new LambdaQueryWrapper<RsmPatrolList>()
                    .eq(RsmPatrolList::getTaskId, task.getId())
                    .eq(RsmPatrolList::getListDate, listDate)
                    .last("limit 1"));
        }
    }

    private RsmUnverifiedRisk ensureUnverifiedRisk(RsmTask task, RsmRisk risk,
                                                   RsmPatrolPoint point, RsmPatrolList list) {
        RsmUnverifiedRisk existing = unverifiedRiskMapper.selectOne(new LambdaQueryWrapper<RsmUnverifiedRisk>()
                .eq(RsmUnverifiedRisk::getTaskId, task.getId())
                .eq(RsmUnverifiedRisk::getPatrolPointId, point.getId())
                .last("limit 1"));
        if (existing != null) {
            if (existing.getPatrolListId() == null) {
                existing.setPatrolListId(list.getId());
                unverifiedRiskMapper.updateById(existing);
            }
            return existing;
        }
        RsmUnverifiedRisk item = new RsmUnverifiedRisk();
        item.setUnverifiedRiskName(risk.getRiskName() + "-" + point.getPatrolName());
        item.setTaskId(task.getId());
        item.setRiskId(risk.getId());
        item.setPatrolPointId(point.getId());
        item.setPatrolListId(list.getId());
        item.setRiskType(risk.getRiskType());
        item.setAdmin(risk.getSupervisor());
        item.setControlStandard(risk.getControlStandard());
        item.setPosition(point.getPosition());
        item.setCheckItem(point.getCheckItem());
        item.setStatus(0);
        item.setCreateBy(task.getCreateBy());
        item.setCreateTime(LocalDateTime.now(clock));
        item.setUpdateTime(LocalDateTime.now(clock));
        try {
            unverifiedRiskMapper.insert(item);
            return item;
        } catch (DuplicateKeyException e) {
            return unverifiedRiskMapper.selectOne(new LambdaQueryWrapper<RsmUnverifiedRisk>()
                    .eq(RsmUnverifiedRisk::getTaskId, task.getId())
                    .eq(RsmUnverifiedRisk::getPatrolPointId, point.getId())
                    .last("limit 1"));
        }
    }

    private int ensurePatrolItem(RsmPatrolList list, RsmPatrolPoint point,
                                 RsmUnverifiedRisk unverified, RsmTask task) {
        long exists = patrolItemMapper.selectCount(new LambdaQueryWrapper<RsmPatrolItem>()
                .eq(RsmPatrolItem::getPatrolListId, list.getId())
                .eq(RsmPatrolItem::getPatrolPointId, point.getId()));
        if (exists > 0) {
            return 0;
        }
        RsmPatrolItem item = new RsmPatrolItem();
        item.setPatrolListId(list.getId());
        item.setPatrolPointId(point.getId());
        item.setUnverifiedRiskId(unverified.getId());
        item.setCheckItem(point.getCheckItem());
        item.setStatus(0);
        item.setCreateTime(LocalDateTime.now(clock));
        item.setUpdateTime(LocalDateTime.now(clock));
        try {
            patrolItemMapper.insert(item);
            return 1;
        } catch (DuplicateKeyException e) {
            log.debug("巡检项已存在，跳过：list={}, point={}", list.getId(), point.getId());
            return 0;
        }
    }

    /** 已查数量 = status<>0 的巡检项数；隐患数 = 关联了隐患的巡检项数。 */
    private void syncListCounters(Long listId) {
        List<RsmPatrolItem> items = patrolItemMapper.selectList(new LambdaQueryWrapper<RsmPatrolItem>()
                .eq(RsmPatrolItem::getPatrolListId, listId));
        int checked = (int) items.stream().filter(i -> i.getStatus() != null && i.getStatus() != 0).count();
        int troubles = (int) items.stream().filter(i -> i.getHiddenTroubleId() != null).count();
        RsmPatrolList update = new RsmPatrolList();
        update.setId(listId);
        update.setCheckedCount(checked);
        update.setHiddenTroubleCount(troubles);
        patrolListMapper.updateById(update);
    }
}

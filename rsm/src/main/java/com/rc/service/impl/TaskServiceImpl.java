package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.dto.TaskVO;
import com.rc.domain.dto.UserDTO;
import com.rc.domain.entity.RsmPatrolList;
import com.rc.domain.entity.RsmRisk;
import com.rc.domain.entity.RsmTask;
import com.rc.mapper.RsmPatrolListMapper;
import com.rc.mapper.RsmRiskMapper;
import com.rc.mapper.RsmTaskMapper;
import com.rc.security.SecurityUtils;
import com.rc.service.RiskService;
import com.rc.service.TaskService;
import com.rc.service.WorkOrderGenerationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 作业与审批。
 *
 * <p>核心业务规则（BL-01）：作业必须关联风险；风险等级 A 必须审批，
 * B/C/D 创建即自动通过；审批通过后由 {@link WorkOrderGenerationService} 生成清单。</p>
 */
@Service
public class TaskServiceImpl implements TaskService {

    /** 只有 A 级需要人工审批。 */
    private static final String LEVEL_A = "A";

    private final RsmTaskMapper taskMapper;
    private final RsmRiskMapper riskMapper;
    private final RsmPatrolListMapper patrolListMapper;
    private final RiskService riskService;
    private final WorkOrderGenerationService generationService;
    private final Clock clock;

    public TaskServiceImpl(RsmTaskMapper taskMapper,
                           RsmRiskMapper riskMapper,
                           RsmPatrolListMapper patrolListMapper,
                           RiskService riskService,
                           WorkOrderGenerationService generationService,
                           Clock clock) {
        this.taskMapper = taskMapper;
        this.riskMapper = riskMapper;
        this.patrolListMapper = patrolListMapper;
        this.riskService = riskService;
        this.generationService = generationService;
        this.clock = clock;
    }

    @Override
    public Result page(long pageNumber, long pageSize, LocalDate taskDate, Integer approvalStatus) {
        LambdaQueryWrapper<RsmTask> query = new LambdaQueryWrapper<RsmTask>()
                .eq(taskDate != null, RsmTask::getTaskDate, taskDate)
                .eq(approvalStatus != null, RsmTask::getApprovalStatus, approvalStatus)
                .orderByDesc(RsmTask::getId);
        Page<RsmTask> page = taskMapper.selectPage(new Page<>(pageNumber, pageSize), query);
        List<TaskVO> records = page.getRecords().stream().map(this::toVO).toList();
        return Result.page(records, page.getTotal());
    }

    @Override
    public Result detail(Long id) {
        return Result.ok(toVO(getRequired(id)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result create(RsmTask task) {
        if (task.getRiskId() == null) {
            throw BusinessException.badRequest("作业必须关联风险库中的风险");
        }
        RsmRisk risk = riskService.getRequired(task.getRiskId());
        if (StrUtil.isBlank(task.getTaskName())) {
            throw BusinessException.badRequest("作业名称不能为空");
        }
        UserDTO operator = SecurityUtils.requireUser();

        task.setId(null);
        task.setRiskLevel(risk.getRiskLevel());
        if (task.getTaskDate() == null) {
            task.setTaskDate(LocalDate.now(clock));
        }
        task.setCreateBy(operator.getUsername());
        task.setCreateTime(LocalDateTime.now(clock));
        task.setUpdateTime(LocalDateTime.now(clock));

        boolean needApproval = LEVEL_A.equals(risk.getRiskLevel());
        if (needApproval) {
            task.setApprovalStatus(0);
            task.setReviewer(null);
            task.setReviewTime(null);
            task.setReviewOpinion(null);
        } else {
            // B/C/D 级自动通过
            task.setApprovalStatus(1);
            task.setReviewer("系统自动通过");
            task.setReviewTime(LocalDateTime.now(clock));
            task.setReviewOpinion("风险等级 " + risk.getRiskLevel() + "，系统自动通过");
        }
        taskMapper.insert(task);
        if (!needApproval) {
            // 生成失败会抛异常，整个创建回滚——避免出现"已通过但没有清单"的悬空作业
            generationService.generate(task);
        }
        return Result.ok(toVO(getRequired(task.getId())));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result update(Long id, RsmTask form) {
        RsmTask existing = getRequired(id);
        if (existing.getApprovalStatus() != null && existing.getApprovalStatus() == 1) {
            throw BusinessException.conflict("已通过审批的作业不能修改");
        }
        if (form.getRiskId() == null) {
            throw BusinessException.badRequest("作业必须关联风险库中的风险");
        }
        RsmRisk risk = riskService.getRequired(form.getRiskId());
        UserDTO operator = SecurityUtils.requireUser();

        form.setId(id);
        form.setRiskLevel(risk.getRiskLevel());
        if (form.getTaskDate() == null) {
            form.setTaskDate(existing.getTaskDate() != null ? existing.getTaskDate() : LocalDate.now(clock));
        }
        if (LEVEL_A.equals(risk.getRiskLevel())) {
            form.setApprovalStatus(0);
            form.setReviewer(null);
            form.setReviewTime(null);
            form.setReviewOpinion(null);
        } else {
            form.setApprovalStatus(1);
            form.setReviewer("系统自动通过");
            form.setReviewTime(LocalDateTime.now(clock));
            form.setReviewOpinion("风险等级 " + risk.getRiskLevel() + "，系统自动通过");
        }
        form.setUpdateBy(operator.getUsername());
        form.setUpdateTime(LocalDateTime.now(clock));
        taskMapper.updateById(form);
        if (!LEVEL_A.equals(risk.getRiskLevel())) {
            generationService.generate(getRequired(id));
        }
        return Result.ok(toVO(getRequired(id)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result approve(Long id, String opinion) {
        RsmTask task = getRequired(id);
        if (!LEVEL_A.equals(task.getRiskLevel())) {
            throw BusinessException.conflict("只有 A 级作业需要审批，B/C/D 级已自动通过");
        }
        if (task.getApprovalStatus() != null && task.getApprovalStatus() == 1) {
            throw BusinessException.conflict("该作业已通过审批");
        }
        UserDTO operator = SecurityUtils.requireUser();

        RsmTask update = new RsmTask();
        update.setId(id);
        update.setApprovalStatus(1);
        update.setReviewerId(operator.getId());
        update.setReviewer(displayName(operator));
        update.setReviewTime(LocalDateTime.now(clock));
        update.setReviewOpinion(StrUtil.blankToDefault(opinion, "同意"));
        update.setUpdateBy(operator.getUsername());
        update.setUpdateTime(LocalDateTime.now(clock));
        taskMapper.updateById(update);

        // 生成前置不满足时抛异常 → 审批一并回滚，作业退回待审批
        generationService.generate(getRequired(id));
        return Result.ok(toVO(getRequired(id)));
    }

    @Override
    public Result reject(Long id, String opinion) {
        RsmTask task = getRequired(id);
        if (!LEVEL_A.equals(task.getRiskLevel())) {
            throw BusinessException.conflict("只有 A 级作业需要审批");
        }
        UserDTO operator = SecurityUtils.requireUser();
        RsmTask update = new RsmTask();
        update.setId(id);
        update.setApprovalStatus(2);
        update.setReviewerId(operator.getId());
        update.setReviewer(displayName(operator));
        update.setReviewTime(LocalDateTime.now(clock));
        update.setReviewOpinion(StrUtil.blankToDefault(opinion, "驳回"));
        update.setUpdateBy(operator.getUsername());
        update.setUpdateTime(LocalDateTime.now(clock));
        taskMapper.updateById(update);
        return Result.ok(toVO(getRequired(id)));
    }

    @Override
    public Result regenerate(Long id) {
        RsmTask task = getRequired(id);
        int created = generationService.generate(task);
        return Result.ok("本次新建巡检项 " + created + " 条", toVO(getRequired(id)));
    }

    @Override
    public long countTodayALevel(LocalDate date) {
        return taskMapper.selectCount(new LambdaQueryWrapper<RsmTask>()
                .eq(RsmTask::getTaskDate, date)
                .eq(RsmTask::getRiskLevel, LEVEL_A)
                .in(RsmTask::getApprovalStatus, 0, 1));
    }

    @Override
    public RsmTask getRequired(Long id) {
        RsmTask task = id == null ? null : taskMapper.selectById(id);
        if (task == null) {
            throw BusinessException.notFound("作业不存在");
        }
        return task;
    }

    private TaskVO toVO(RsmTask task) {
        TaskVO vo = TaskVO.from(task);
        if (task.getRiskId() != null) {
            RsmRisk risk = riskMapper.selectById(task.getRiskId());
            vo.setRiskName(risk == null ? null : risk.getRiskName());
        }
        RsmPatrolList list = patrolListMapper.selectOne(new LambdaQueryWrapper<RsmPatrolList>()
                .eq(RsmPatrolList::getTaskId, task.getId())
                .orderByDesc(RsmPatrolList::getId)
                .last("limit 1"));
        vo.setPatrolListId(list == null ? null : list.getId());
        return vo;
    }

    private String displayName(UserDTO user) {
        return user.getNickName() != null ? user.getNickName() : user.getUsername();
    }
}

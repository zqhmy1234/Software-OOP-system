package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.dto.PatrolListVO;
import com.rc.domain.dto.PatrolStatsVO;
import com.rc.domain.dto.UnverifiedRiskVO;
import com.rc.domain.entity.RsmPatrolItem;
import com.rc.domain.entity.RsmPatrolList;
import com.rc.domain.entity.RsmTask;
import com.rc.mapper.PatrolQueryMapper;
import com.rc.mapper.RsmPatrolItemMapper;
import com.rc.mapper.RsmPatrolListMapper;
import com.rc.mapper.RsmTaskMapper;
import com.rc.service.PatrolQueryService;
import com.rc.service.PatrolService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * 巡查查询实现：全部从 MVP 已有的 rsm_patrol_list / rsm_patrol_item / rsm_unverified_risk 派生，
 * 不新增表，也不修改 MVP 的写入逻辑。
 */
@Service
public class PatrolQueryServiceImpl implements PatrolQueryService {

    /** 不传日期时的默认统计窗口：最近 7 天（含今天）。 */
    private static final int DEFAULT_DAYS = 7;

    private final RsmPatrolListMapper listMapper;
    private final RsmPatrolItemMapper itemMapper;
    private final RsmTaskMapper taskMapper;
    private final PatrolQueryMapper patrolQueryMapper;
    private final PatrolService patrolService;
    private final Clock clock;

    public PatrolQueryServiceImpl(RsmPatrolListMapper listMapper,
                                  RsmPatrolItemMapper itemMapper,
                                  RsmTaskMapper taskMapper,
                                  PatrolQueryMapper patrolQueryMapper,
                                  PatrolService patrolService,
                                  Clock clock) {
        this.listMapper = listMapper;
        this.itemMapper = itemMapper;
        this.taskMapper = taskMapper;
        this.patrolQueryMapper = patrolQueryMapper;
        this.patrolService = patrolService;
        this.clock = clock;
    }

    @Override
    public Result stats(LocalDate startDate, LocalDate endDate) {
        LocalDate end = endDate == null ? LocalDate.now(clock) : endDate;
        LocalDate start = startDate == null ? end.minusDays(DEFAULT_DAYS - 1L) : startDate;
        if (start.isAfter(end)) {
            throw BusinessException.badRequest("开始日期不能晚于结束日期");
        }
        // 先把过期的未完成清单刷新掉，否则统计会把已过期算成未完成
        patrolService.refreshOverdue();

        List<RsmPatrolList> lists = listMapper.selectList(new LambdaQueryWrapper<RsmPatrolList>()
                .eq(RsmPatrolList::getDelFlag, 0)
                .ge(RsmPatrolList::getListDate, start)
                .le(RsmPatrolList::getListDate, end));
        long total = lists.size();
        long finished = lists.stream().filter(l -> l.getStatus() != null && l.getStatus() == 1).count();
        long overdue = lists.stream().filter(l -> l.getStatus() != null && l.getStatus() == 2).count();
        long lateFinished = lists.stream()
                .filter(l -> l.getStatus() != null && l.getStatus() == 1 && l.getLateFlag() != null && l.getLateFlag() == 1)
                .count();

        long itemTotal = 0;
        long itemChecked = 0;
        long troubleFound = 0;
        if (!lists.isEmpty()) {
            List<Long> listIds = lists.stream().map(RsmPatrolList::getId).toList();
            List<RsmPatrolItem> items = itemMapper.selectList(new LambdaQueryWrapper<RsmPatrolItem>()
                    .in(RsmPatrolItem::getPatrolListId, listIds));
            itemTotal = items.size();
            itemChecked = items.stream().filter(i -> i.getStatus() != null && i.getStatus() != 0).count();
            troubleFound = items.stream().filter(i -> i.getHiddenTroubleId() != null).count();
        }

        PatrolStatsVO vo = new PatrolStatsVO();
        vo.setStartDate(start);
        vo.setEndDate(end);
        vo.setListTotal(total);
        vo.setListFinished(finished);
        vo.setListOverdue(overdue);
        vo.setLateFinished(lateFinished);
        vo.setCompletionRate(total == 0 ? null : rate(finished, total));
        vo.setItemTotal(itemTotal);
        vo.setItemChecked(itemChecked);
        vo.setTroubleFound(troubleFound);
        vo.setCheckedRate(itemTotal == 0 ? null : rate(itemChecked, itemTotal));
        return Result.ok(vo);
    }

    @Override
    public Result records(long pageNumber, long pageSize, LocalDate startDate, LocalDate endDate, Integer status) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw BusinessException.badRequest("开始日期不能晚于结束日期");
        }
        patrolService.refreshOverdue();
        LambdaQueryWrapper<RsmPatrolList> query = new LambdaQueryWrapper<RsmPatrolList>()
                .eq(RsmPatrolList::getDelFlag, 0)
                .ge(startDate != null, RsmPatrolList::getListDate, startDate)
                .le(endDate != null, RsmPatrolList::getListDate, endDate)
                .eq(status != null, RsmPatrolList::getStatus, status)
                .orderByDesc(RsmPatrolList::getListDate)
                .orderByDesc(RsmPatrolList::getId);
        Page<RsmPatrolList> page = listMapper.selectPage(new Page<>(pageNumber, pageSize), query);
        List<PatrolListVO> records = page.getRecords().stream().map(this::toVO).toList();
        return Result.page(records, page.getTotal());
    }

    @Override
    public Result pageUnverifiedRisks(long pageNumber, long pageSize, Long checklistId, Long taskId,
                                      Long pointId, Integer status, String keyword) {
        Page<UnverifiedRiskVO> page = new Page<>(pageNumber, pageSize);
        IPage<UnverifiedRiskVO> result = patrolQueryMapper.pageUnverifiedRisks(page, checklistId, taskId,
                pointId, status, StrUtil.trimToNull(keyword));
        return Result.page(result.getRecords(), result.getTotal());
    }

    @Override
    public Result unverifiedRiskDetail(Long id) {
        UnverifiedRiskVO vo = id == null ? null : patrolQueryMapper.getUnverifiedRisk(id);
        if (vo == null) {
            throw BusinessException.notFound("待查项不存在");
        }
        return Result.ok(vo);
    }

    private PatrolListVO toVO(RsmPatrolList list) {
        PatrolListVO vo = PatrolListVO.from(list);
        if (list.getTaskId() != null) {
            RsmTask task = taskMapper.selectById(list.getTaskId());
            vo.setTaskName(task == null ? null : task.getTaskName());
        }
        long total = itemMapper.selectCount(new LambdaQueryWrapper<RsmPatrolItem>()
                .eq(RsmPatrolItem::getPatrolListId, list.getId()));
        vo.setTotalCount((int) total);
        vo.setHighlight(LocalDate.now(clock).equals(list.getListDate())
                && list.getStatus() != null && list.getStatus() == 0);
        return vo;
    }

    /** 保留一位小数，如 66.7。 */
    private Double rate(long part, long total) {
        return BigDecimal.valueOf(part * 100.0 / total)
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();
    }
}

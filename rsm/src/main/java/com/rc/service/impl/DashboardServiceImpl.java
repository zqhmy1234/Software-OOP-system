package com.rc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rc.common.Result;
import com.rc.domain.dto.DashboardVO;
import com.rc.domain.entity.RsmPatrolList;
import com.rc.domain.entity.RsmSnapshot;
import com.rc.mapper.RsmPatrolListMapper;
import com.rc.mapper.RsmSnapshotMapper;
import com.rc.service.DashboardService;
import com.rc.service.HiddenTroubleService;
import com.rc.service.PatrolService;
import com.rc.service.TaskService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;

/**
 * 今日看板：三个数字，不缓存，前端 30 秒轮询。
 */
@Service
public class DashboardServiceImpl implements DashboardService {

    private final RsmPatrolListMapper listMapper;
    private final RsmSnapshotMapper snapshotMapper;
    private final PatrolService patrolService;
    private final HiddenTroubleService troubleService;
    private final TaskService taskService;
    private final Clock clock;

    public DashboardServiceImpl(RsmPatrolListMapper listMapper,
                                RsmSnapshotMapper snapshotMapper,
                                PatrolService patrolService,
                                HiddenTroubleService troubleService,
                                TaskService taskService,
                                Clock clock) {
        this.listMapper = listMapper;
        this.snapshotMapper = snapshotMapper;
        this.patrolService = patrolService;
        this.troubleService = troubleService;
        this.taskService = taskService;
        this.clock = clock;
    }

    @Override
    public Result today() {
        // 先刷新过期，保证"完成率"用的是最新状态
        patrolService.refreshOverdue();
        LocalDate today = LocalDate.now(clock);

        long total = listMapper.selectCount(new LambdaQueryWrapper<RsmPatrolList>()
                .eq(RsmPatrolList::getListDate, today)
                .eq(RsmPatrolList::getDelFlag, 0));
        long finished = listMapper.selectCount(new LambdaQueryWrapper<RsmPatrolList>()
                .eq(RsmPatrolList::getListDate, today)
                .eq(RsmPatrolList::getDelFlag, 0)
                .eq(RsmPatrolList::getStatus, 1));

        DashboardVO vo = new DashboardVO();
        vo.setTodayListTotal(total);
        vo.setTodayListFinished(finished);
        vo.setPatrolCompletionRate(total == 0 ? null : rate(finished, total));
        vo.setOverdueTroubleCount(troubleService.countOverdue(today));
        vo.setTodayALevelTaskCount(taskService.countTodayALevel(today));
        vo.setPendingSnapshotCount(snapshotMapper.selectCount(new LambdaQueryWrapper<RsmSnapshot>()
                .eq(RsmSnapshot::getStatus, 0)));
        return Result.ok(vo);
    }

    /** 保留一位小数，如 66.7。 */
    private Double rate(long finished, long total) {
        return BigDecimal.valueOf(finished * 100.0 / total)
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();
    }
}

package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.dto.TroubleStatsVO;
import com.rc.domain.entity.RsmHiddenTrouble;
import com.rc.domain.entity.RsmHiddenTroubleRecord;
import com.rc.domain.enums.TroubleStatus;
import com.rc.mapper.RsmHiddenTroubleMapper;
import com.rc.mapper.RsmHiddenTroubleRecordMapper;
import com.rc.service.TroubleRecordService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 隐患处理记录查询与台账统计。
 *
 * <p>记录本身由 MVP 的 HiddenTroubleServiceImpl 在每次状态迁移时写入
 * （REPORT/AUDIT/ASSIGN/RECTIFY/REVIEW），这里只读不写，不改变五态流程。</p>
 */
@Service
public class TroubleRecordServiceImpl implements TroubleRecordService {

    /** 不传日期时的默认统计窗口：最近 30 天（含今天）。 */
    private static final int DEFAULT_DAYS = 30;

    private final RsmHiddenTroubleRecordMapper recordMapper;
    private final RsmHiddenTroubleMapper troubleMapper;
    private final Clock clock;

    public TroubleRecordServiceImpl(RsmHiddenTroubleRecordMapper recordMapper,
                                    RsmHiddenTroubleMapper troubleMapper,
                                    Clock clock) {
        this.recordMapper = recordMapper;
        this.troubleMapper = troubleMapper;
        this.clock = clock;
    }

    @Override
    public Result recordsOf(Long troubleId) {
        RsmHiddenTrouble trouble = troubleId == null ? null : troubleMapper.selectById(troubleId);
        if (trouble == null) {
            throw BusinessException.notFound("隐患不存在");
        }
        List<RsmHiddenTroubleRecord> records = recordMapper.selectList(
                new LambdaQueryWrapper<RsmHiddenTroubleRecord>()
                        .eq(RsmHiddenTroubleRecord::getTroubleId, troubleId)
                        .orderByAsc(RsmHiddenTroubleRecord::getCreateTime)
                        .orderByAsc(RsmHiddenTroubleRecord::getId));
        return Result.ok(records);
    }

    @Override
    public Result pageRecords(long pageNumber, long pageSize, String action, Long troubleId, Long operatorId) {
        LambdaQueryWrapper<RsmHiddenTroubleRecord> query = new LambdaQueryWrapper<RsmHiddenTroubleRecord>()
                .eq(StrUtil.isNotBlank(action), RsmHiddenTroubleRecord::getAction, StrUtil.trimToNull(action))
                .eq(troubleId != null, RsmHiddenTroubleRecord::getTroubleId, troubleId)
                .eq(operatorId != null, RsmHiddenTroubleRecord::getOperatorId, operatorId)
                .orderByDesc(RsmHiddenTroubleRecord::getId);
        Page<RsmHiddenTroubleRecord> page = recordMapper.selectPage(new Page<>(pageNumber, pageSize), query);
        return Result.page(page.getRecords(), page.getTotal());
    }

    @Override
    public Result stats(LocalDate startDate, LocalDate endDate) {
        LocalDate end = endDate == null ? LocalDate.now(clock) : endDate;
        LocalDate start = startDate == null ? end.minusDays(DEFAULT_DAYS - 1L) : startDate;
        if (start.isAfter(end)) {
            throw BusinessException.badRequest("开始日期不能晚于结束日期");
        }
        LocalDateTime from = start.atStartOfDay();
        LocalDateTime to = end.plusDays(1).atStartOfDay();
        List<RsmHiddenTrouble> troubles = troubleMapper.selectList(new LambdaQueryWrapper<RsmHiddenTrouble>()
                .ge(RsmHiddenTrouble::getCreateTime, from)
                .lt(RsmHiddenTrouble::getCreateTime, to));

        LocalDateTime now = LocalDateTime.now(clock);
        TroubleStatsVO vo = new TroubleStatsVO();
        vo.setStartDate(start);
        vo.setEndDate(end);
        vo.setTotal(troubles.size());
        for (RsmHiddenTrouble t : troubles) {
            int status = t.getStatus() == null ? -1 : t.getStatus();
            switch (status) {
                case TroubleStatus.PENDING_AUDIT -> vo.setPendingAudit(vo.getPendingAudit() + 1);
                case TroubleStatus.PENDING_ASSIGN -> vo.setPendingAssign(vo.getPendingAssign() + 1);
                case TroubleStatus.RECTIFYING -> vo.setRectifying(vo.getRectifying() + 1);
                case TroubleStatus.PENDING_REVIEW -> vo.setPendingReview(vo.getPendingReview() + 1);
                case TroubleStatus.CLOSED -> vo.setClosed(vo.getClosed() + 1);
                default -> {
                }
            }
            if (t.getDeadline() != null && t.getDeadline().isBefore(now) && status != TroubleStatus.CLOSED) {
                vo.setOverdue(vo.getOverdue() + 1);
            }
            int source = t.getSource() == null ? 0 : t.getSource();
            switch (source) {
                case 0 -> vo.setFromPatrol(vo.getFromPatrol() + 1);
                case 1 -> vo.setFromSnapshot(vo.getFromSnapshot() + 1);
                default -> vo.setFromManual(vo.getFromManual() + 1);
            }
        }
        long total = vo.getTotal();
        vo.setClosedRate(total == 0 ? null : percent(vo.getClosed(), total));

        // 平均闭环时长：只看已闭环且有闭环时间的
        List<RsmHiddenTrouble> closedList = troubles.stream()
                .filter(t -> t.getStatus() != null && t.getStatus() == TroubleStatus.CLOSED
                        && t.getCreateTime() != null && t.getCloseTime() != null)
                .toList();
        if (closedList.isEmpty()) {
            vo.setAvgCloseHours(null);
        } else {
            double avgMinutes = closedList.stream()
                    .mapToLong(t -> Duration.between(t.getCreateTime(), t.getCloseTime()).toMinutes())
                    .average().orElse(0);
            vo.setAvgCloseHours(round1(avgMinutes / 60.0));
        }
        return Result.ok(vo);
    }

    private Double percent(long part, long total) {
        return round1(part * 100.0 / total);
    }

    private Double round1(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}

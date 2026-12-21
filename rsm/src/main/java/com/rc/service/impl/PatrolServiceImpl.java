package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.dto.PatrolItemVO;
import com.rc.domain.dto.PatrolListVO;
import com.rc.domain.entity.RsmPatrolItem;
import com.rc.domain.entity.RsmPatrolList;
import com.rc.domain.entity.RsmPatrolPoint;
import com.rc.domain.entity.RsmTask;
import com.rc.mapper.RsmPatrolItemMapper;
import com.rc.mapper.RsmPatrolListMapper;
import com.rc.mapper.RsmPatrolPointMapper;
import com.rc.mapper.RsmTaskMapper;
import com.rc.service.PatrolPointService;
import com.rc.service.PatrolService;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 巡查清单查询。
 *
 * <p>"已过期"是惰性刷新的：每次查询前先把过截止时间的未完成清单置为 2，
 * 这样不需要定时任务（MVP 明确砍掉定时任务）。</p>
 */
@Service
public class PatrolServiceImpl implements PatrolService {

    private final RsmPatrolListMapper listMapper;
    private final RsmPatrolItemMapper itemMapper;
    private final RsmPatrolPointMapper pointMapper;
    private final RsmTaskMapper taskMapper;
    private final PatrolPointService pointService;
    private final Clock clock;

    public PatrolServiceImpl(RsmPatrolListMapper listMapper,
                             RsmPatrolItemMapper itemMapper,
                             RsmPatrolPointMapper pointMapper,
                             RsmTaskMapper taskMapper,
                             PatrolPointService pointService,
                             Clock clock) {
        this.listMapper = listMapper;
        this.itemMapper = itemMapper;
        this.pointMapper = pointMapper;
        this.taskMapper = taskMapper;
        this.pointService = pointService;
        this.clock = clock;
    }

    @Override
    public Result pageLists(long pageNumber, long pageSize, LocalDate listDate, Integer status) {
        refreshOverdue();
        LambdaQueryWrapper<RsmPatrolList> query = new LambdaQueryWrapper<RsmPatrolList>()
                .eq(RsmPatrolList::getDelFlag, 0)
                .eq(listDate != null, RsmPatrolList::getListDate, listDate)
                .eq(status != null, RsmPatrolList::getStatus, status)
                .orderByDesc(RsmPatrolList::getId);
        Page<RsmPatrolList> page = listMapper.selectPage(new Page<>(pageNumber, pageSize), query);
        List<PatrolListVO> records = page.getRecords().stream().map(this::toVO).toList();
        return Result.page(records, page.getTotal());
    }

    @Override
    public Result todayLists() {
        return Result.ok(todayListVOs());
    }

    private List<PatrolListVO> todayListVOs() {
        refreshOverdue();
        LocalDate today = LocalDate.now(clock);
        return listMapper.selectList(new LambdaQueryWrapper<RsmPatrolList>()
                        .eq(RsmPatrolList::getDelFlag, 0)
                        .eq(RsmPatrolList::getListDate, today)
                        .orderByAsc(RsmPatrolList::getId))
                .stream().map(this::toVO).toList();
    }

    @Override
    public Result listDetail(Long listId) {
        RsmPatrolList list = listId == null ? null : listMapper.selectById(listId);
        if (list == null) {
            throw BusinessException.notFound("巡查清单不存在");
        }
        PatrolListVO vo = toVO(list);
        vo.setItems(itemsOf(list.getId()));
        return Result.ok(vo);
    }

    @Override
    public Result scan(String code) {
        var point = pointService.findByQrCode(code);
        refreshOverdue();
        LocalDate today = LocalDate.now(clock);
        List<Long> todayListIds = listMapper.selectList(new LambdaQueryWrapper<RsmPatrolList>()
                        .select(RsmPatrolList::getId)
                        .eq(RsmPatrolList::getListDate, today)
                        .eq(RsmPatrolList::getDelFlag, 0))
                .stream().map(RsmPatrolList::getId).toList();
        List<RsmPatrolItem> items = todayListIds.isEmpty() ? List.of()
                : itemMapper.selectList(new LambdaQueryWrapper<RsmPatrolItem>()
                .eq(RsmPatrolItem::getPatrolPointId, point.getId())
                .in(RsmPatrolItem::getPatrolListId, todayListIds)
                .orderByAsc(RsmPatrolItem::getId));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("point", point);
        data.put("items", items.stream().map(this::toItemVO).toList());
        return Result.ok(data);
    }

    @Override
    public int refreshOverdue() {
        LocalDateTime now = LocalDateTime.now(clock);
        return listMapper.update(null, new LambdaUpdateWrapper<RsmPatrolList>()
                .set(RsmPatrolList::getStatus, 2)
                .eq(RsmPatrolList::getStatus, 0)
                .eq(RsmPatrolList::getDelFlag, 0)
                .lt(RsmPatrolList::getDeadline, now));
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
        // 当日未完成 → 标黄
        vo.setHighlight(LocalDate.now(clock).equals(list.getListDate())
                && list.getStatus() != null && list.getStatus() == 0);
        return vo;
    }

    private List<PatrolItemVO> itemsOf(Long listId) {
        return itemMapper.selectList(new LambdaQueryWrapper<RsmPatrolItem>()
                        .eq(RsmPatrolItem::getPatrolListId, listId)
                        .orderByAsc(RsmPatrolItem::getId))
                .stream().map(this::toItemVO).toList();
    }

    private PatrolItemVO toItemVO(RsmPatrolItem item) {
        PatrolItemVO vo = PatrolItemVO.from(item);
        RsmPatrolPoint point = item.getPatrolPointId() == null ? null
                : pointMapper.selectById(item.getPatrolPointId());
        if (point != null) {
            vo.setPointName(point.getPatrolName());
            vo.setPosition(point.getPosition());
        }
        if (StrUtil.isBlank(vo.getCheckItem()) && point != null) {
            vo.setCheckItem(point.getCheckItem());
        }
        return vo;
    }
}

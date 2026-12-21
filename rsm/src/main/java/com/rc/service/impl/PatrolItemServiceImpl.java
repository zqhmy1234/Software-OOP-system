package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.dto.ItemSubmitForm;
import com.rc.domain.dto.PatrolItemVO;
import com.rc.domain.dto.UserDTO;
import com.rc.domain.entity.RsmPatrolItem;
import com.rc.domain.entity.RsmPatrolList;
import com.rc.domain.entity.RsmPatrolPoint;
import com.rc.domain.entity.RsmRisk;
import com.rc.domain.entity.RsmUnverifiedRisk;
import com.rc.mapper.RsmPatrolItemMapper;
import com.rc.mapper.RsmPatrolListMapper;
import com.rc.mapper.RsmPatrolPointMapper;
import com.rc.mapper.RsmRiskMapper;
import com.rc.mapper.RsmUnverifiedRiskMapper;
import com.rc.security.SecurityUtils;
import com.rc.service.HiddenTroubleService;
import com.rc.service.PatrolItemService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 巡检项提交（BL-03）。
 *
 * <p>规则：每项必须带图片；提交结果只有"未发现隐患(2)"和"发现隐患(3)"两种；
 * 发现隐患时自动生成一条待审核隐患。重复提交靠 CAS + clientSubmitId 幂等。</p>
 */
@Service
public class PatrolItemServiceImpl implements PatrolItemService {

    private static final int STATUS_UNDISCOVERED = 2;
    private static final int STATUS_DISCOVERED = 3;

    private final RsmPatrolItemMapper itemMapper;
    private final RsmPatrolListMapper listMapper;
    private final RsmPatrolPointMapper pointMapper;
    private final RsmUnverifiedRiskMapper unverifiedRiskMapper;
    private final RsmRiskMapper riskMapper;
    private final HiddenTroubleService troubleService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public PatrolItemServiceImpl(RsmPatrolItemMapper itemMapper,
                                 RsmPatrolListMapper listMapper,
                                 RsmPatrolPointMapper pointMapper,
                                 RsmUnverifiedRiskMapper unverifiedRiskMapper,
                                 RsmRiskMapper riskMapper,
                                 HiddenTroubleService troubleService,
                                 ObjectMapper objectMapper,
                                 Clock clock) {
        this.itemMapper = itemMapper;
        this.listMapper = listMapper;
        this.pointMapper = pointMapper;
        this.unverifiedRiskMapper = unverifiedRiskMapper;
        this.riskMapper = riskMapper;
        this.troubleService = troubleService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result submit(Long itemId, ItemSubmitForm form) {
        RsmPatrolItem item = itemId == null ? null : itemMapper.selectById(itemId);
        if (item == null) {
            throw BusinessException.notFound("巡检项不存在");
        }
        validate(form);

        // 已完成的项：同一 clientSubmitId 视为重复同步，直接返回当前结果
        if (item.getStatus() != null && item.getStatus() != 0) {
            if (StrUtil.isNotBlank(form.getClientSubmitId())
                    && form.getClientSubmitId().equals(item.getClientSubmitId())) {
                return Result.ok("该巡检项已提交", PatrolItemVO.from(item));
            }
            throw BusinessException.conflict("该巡检项已完成，不能重复提交");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        UserDTO operator = SecurityUtils.requireUser();
        String metaJson = toJson(form);

        // CAS：只有 status=0 才能更新，避免并发重复提交
        int rows = itemMapper.update(null, new LambdaUpdateWrapper<RsmPatrolItem>()
                .set(RsmPatrolItem::getStatus, form.getStatus())
                .set(RsmPatrolItem::getHandlerImg, form.getImgPath())
                .set(RsmPatrolItem::getHandlerDesc, form.getDesc())
                .set(RsmPatrolItem::getPhotoMeta, metaJson)
                .set(RsmPatrolItem::getHandlerId, operator.getId())
                .set(RsmPatrolItem::getHandlerName, displayName(operator))
                .set(RsmPatrolItem::getCheckTime, now)
                .set(RsmPatrolItem::getClientSubmitId, form.getClientSubmitId())
                .set(RsmPatrolItem::getUpdateTime, now)
                .eq(RsmPatrolItem::getId, itemId)
                .eq(RsmPatrolItem::getStatus, 0));
        if (rows == 0) {
            RsmPatrolItem latest = itemMapper.selectById(itemId);
            if (latest != null && StrUtil.isNotBlank(form.getClientSubmitId())
                    && form.getClientSubmitId().equals(latest.getClientSubmitId())) {
                return Result.ok("该巡检项已提交", PatrolItemVO.from(latest));
            }
            throw BusinessException.conflict("该巡检项已完成，不能重复提交");
        }

        RsmPatrolItem updated = itemMapper.selectById(itemId);

        if (form.getStatus() == STATUS_DISCOVERED) {
            RsmPatrolPoint point = pointMapper.selectById(updated.getPatrolPointId());
            Long troubleId = troubleService.createFromPatrol(
                    updated.getId(),
                    buildTroubleTitle(point),
                    StrUtil.blankToDefault(form.getDesc(), "巡查时发现隐患"),
                    form.getImgPath(),
                    metaJson,
                    point == null ? null : point.getPosition(),
                    riskLevelOf(updated));

            RsmPatrolItem link = new RsmPatrolItem();
            link.setId(updated.getId());
            link.setHiddenTroubleId(troubleId);
            link.setUpdateTime(now);
            itemMapper.updateById(link);
            updated.setHiddenTroubleId(troubleId);
        }

        syncList(updated);
        return Result.ok("提交成功", PatrolItemVO.from(updated));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result sync(List<ItemSubmitForm> forms) {
        if (forms == null || forms.isEmpty()) {
            throw BusinessException.badRequest("没有待同步的巡检记录");
        }
        List<Map<String, Object>> results = new ArrayList<>();
        for (ItemSubmitForm form : forms) {
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("clientSubmitId", form.getClientSubmitId());
            try {
                submit(form.getItemId(), form);
                one.put("success", true);
            } catch (BusinessException e) {
                // 逐条返回失败原因，避免一条坏数据卡住整个离线队列
                one.put("success", false);
                one.put("message", e.getMessage());
            }
            results.add(one);
        }
        return Result.ok(results);
    }

    /** 重新统计清单已查/隐患数，并按完成情况推进清单状态。 */
    private void syncList(RsmPatrolItem changedItem) {
        Long listId = changedItem.getPatrolListId();
        List<RsmPatrolItem> items = itemMapper.selectList(new LambdaQueryWrapper<RsmPatrolItem>()
                .eq(RsmPatrolItem::getPatrolListId, listId));
        int total = items.size();
        int checked = (int) items.stream().filter(i -> i.getStatus() != null && i.getStatus() != 0).count();
        int troubles = (int) items.stream().filter(i -> i.getHiddenTroubleId() != null).count();

        RsmPatrolList list = listMapper.selectById(listId);
        if (list == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        boolean allDone = total > 0 && checked == total;
        boolean overdue = (list.getDeadline() != null && now.isAfter(list.getDeadline()))
                || (list.getStatus() != null && list.getStatus() == 2);

        LambdaUpdateWrapper<RsmPatrolList> update = new LambdaUpdateWrapper<RsmPatrolList>()
                .set(RsmPatrolList::getCheckedCount, checked)
                .set(RsmPatrolList::getHiddenTroubleCount, troubles)
                .set(RsmPatrolList::getUpdateTime, now)
                .eq(RsmPatrolList::getId, listId);
        if (allDone) {
            update.set(RsmPatrolList::getStatus, 1)
                    .set(RsmPatrolList::getFinishTime, now)
                    .set(RsmPatrolList::getLateFlag, overdue ? 1 : 0);
        } else {
            update.set(RsmPatrolList::getStatus, overdue ? 2 : 0);
        }
        listMapper.update(null, update);

        // 巡查点最近巡查时间
        if (changedItem.getPatrolPointId() != null) {
            RsmPatrolPoint point = pointMapper.selectById(changedItem.getPatrolPointId());
            if (point != null) {
                RsmPatrolPoint touch = new RsmPatrolPoint();
                touch.setId(point.getId());
                touch.setLastPatrolTime(now);
                touch.setPatrolFrequency((point.getPatrolFrequency() == null ? 0 : point.getPatrolFrequency()) + 1);
                pointMapper.updateById(touch);
            }
        }
    }

    private String riskLevelOf(RsmPatrolItem item) {
        RsmUnverifiedRisk unverified = item.getUnverifiedRiskId() == null ? null
                : unverifiedRiskMapper.selectById(item.getUnverifiedRiskId());
        if (unverified == null || unverified.getRiskId() == null) {
            return null;
        }
        RsmRisk risk = riskMapper.selectById(unverified.getRiskId());
        return risk == null ? null : risk.getRiskLevel();
    }

    private String buildTroubleTitle(RsmPatrolPoint point) {
        String base = point != null ? point.getPatrolName() : "巡查";
        String title = base + "发现隐患";
        return title.length() > 64 ? title.substring(0, 64) : title;
    }

    private void validate(ItemSubmitForm form) {
        if (form == null) {
            throw BusinessException.badRequest("提交内容不能为空");
        }
        if (form.getStatus() == null
                || (form.getStatus() != STATUS_UNDISCOVERED && form.getStatus() != STATUS_DISCOVERED)) {
            throw BusinessException.badRequest("提交结果只能是 2（未发现隐患）或 3（发现隐患）");
        }
        if (StrUtil.isBlank(form.getImgPath())) {
            throw BusinessException.badRequest("每个巡检项必须拍照后才能提交");
        }
    }

    private String toJson(ItemSubmitForm form) {
        if (form.getMeta() == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(form.getMeta());
        } catch (JsonProcessingException e) {
            throw BusinessException.badRequest("照片元数据格式不正确");
        }
    }

    private String displayName(UserDTO user) {
        return user.getNickName() != null ? user.getNickName() : user.getUsername();
    }
}

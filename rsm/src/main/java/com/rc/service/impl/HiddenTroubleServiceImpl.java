package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.dto.UserDTO;
import com.rc.domain.entity.RsmHiddenTrouble;
import com.rc.domain.entity.RsmHiddenTroubleRecord;
import com.rc.domain.entity.RsmUser;
import com.rc.domain.enums.TroubleStatus;
import com.rc.mapper.RsmHiddenTroubleMapper;
import com.rc.mapper.RsmHiddenTroubleRecordMapper;
import com.rc.mapper.RsmUserMapper;
import com.rc.security.SecurityUtils;
import com.rc.service.HiddenTroubleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * 隐患五态闭环。
 *
 * <p>所有状态迁移都在这里集中校验，非法迁移返回 409；每次迁移写一条
 * {@code rsm_hidden_trouble_record}，构成台账时间线。</p>
 */
@Service
public class HiddenTroubleServiceImpl implements HiddenTroubleService {

    private final RsmHiddenTroubleMapper troubleMapper;
    private final RsmHiddenTroubleRecordMapper recordMapper;
    private final RsmUserMapper userMapper;
    private final Clock clock;

    public HiddenTroubleServiceImpl(RsmHiddenTroubleMapper troubleMapper,
                                    RsmHiddenTroubleRecordMapper recordMapper,
                                    RsmUserMapper userMapper,
                                    Clock clock) {
        this.troubleMapper = troubleMapper;
        this.recordMapper = recordMapper;
        this.userMapper = userMapper;
        this.clock = clock;
    }

    @Override
    public Result page(long pageNumber, long pageSize, Integer status, Integer source,
                       Boolean overdueOnly, String keyword, LocalDate today) {
        LambdaQueryWrapper<RsmHiddenTrouble> query = new LambdaQueryWrapper<RsmHiddenTrouble>()
                .eq(status != null, RsmHiddenTrouble::getStatus, status)
                .eq(source != null, RsmHiddenTrouble::getSource, source)
                .orderByDesc(RsmHiddenTrouble::getId);
        if (StrUtil.isNotBlank(keyword)) {
            query.and(w -> w.like(RsmHiddenTrouble::getTroubleTitle, keyword)
                    .or().like(RsmHiddenTrouble::getLocation, keyword));
        }
        if (Boolean.TRUE.equals(overdueOnly)) {
            // 超期 = 未闭环且已过整改期限
            query.lt(RsmHiddenTrouble::getDeadline, LocalDateTime.now(clock))
                    .in(RsmHiddenTrouble::getStatus,
                            TroubleStatus.PENDING_ASSIGN, TroubleStatus.RECTIFYING, TroubleStatus.PENDING_REVIEW);
        }
        Page<RsmHiddenTrouble> page = troubleMapper.selectPage(new Page<>(pageNumber, pageSize), query);
        return Result.page(page.getRecords(), page.getTotal());
    }

    @Override
    public Result detail(Long id) {
        RsmHiddenTrouble trouble = require(id);
        List<RsmHiddenTroubleRecord> records = recordMapper.selectList(
                new LambdaQueryWrapper<RsmHiddenTroubleRecord>()
                        .eq(RsmHiddenTroubleRecord::getTroubleId, id)
                        .orderByAsc(RsmHiddenTroubleRecord::getCreateTime)
                        .orderByAsc(RsmHiddenTroubleRecord::getId));
        var data = new java.util.LinkedHashMap<String, Object>();
        data.put("trouble", trouble);
        data.put("statusLabel", TroubleStatus.label(trouble.getStatus()));
        data.put("records", records);
        return Result.ok(data);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createFromPatrol(Long itemId, String title, String desc, String imgPath, String meta,
                                 String location, String riskLevel) {
        UserDTO operator = SecurityUtils.requireUser();
        RsmHiddenTrouble trouble = new RsmHiddenTrouble();
        trouble.setTroubleTitle(limit(title, 64));
        trouble.setCreatorId(operator.getId());
        trouble.setCreatorName(displayName(operator));
        trouble.setPhone(operator.getPhone());
        trouble.setTroubleImgPath(imgPath);
        trouble.setTroubleDesc(desc);
        trouble.setStatus(TroubleStatus.PENDING_AUDIT);
        trouble.setTroubleClassify(0);
        trouble.setRiskLevel(riskLevel);
        trouble.setSource(0);
        trouble.setRelationId(itemId);
        trouble.setLocation(location);
        trouble.setPhotoMeta(meta);
        trouble.setCreateTime(LocalDateTime.now(clock));
        trouble.setUpdateTime(LocalDateTime.now(clock));
        troubleMapper.insert(trouble);
        writeRecord(trouble.getId(), "REPORT", null, TroubleStatus.PENDING_AUDIT, operator, "巡查发现并上报", imgPath);
        return trouble.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createFromSnapshot(Long snapshotId, String title, String desc, String imgPath, String meta,
                                   String location, Long creatorId, String creatorName) {
        RsmHiddenTrouble trouble = new RsmHiddenTrouble();
        trouble.setTroubleTitle(limit(title, 64));
        trouble.setCreatorId(creatorId);
        trouble.setCreatorName(creatorName);
        trouble.setTroubleImgPath(imgPath);
        trouble.setTroubleDesc(desc);
        trouble.setStatus(TroubleStatus.PENDING_AUDIT);
        trouble.setTroubleClassify(0);
        trouble.setSource(1);
        trouble.setRelationId(snapshotId);
        trouble.setLocation(location);
        trouble.setPhotoMeta(meta);
        trouble.setCreateTime(LocalDateTime.now(clock));
        trouble.setUpdateTime(LocalDateTime.now(clock));
        troubleMapper.insert(trouble);
        writeRecord(trouble.getId(), "REPORT", null, TroubleStatus.PENDING_AUDIT,
                SecurityUtils.requireUser(), "随手拍定性为隐患", imgPath);
        return trouble.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result audit(Long id, boolean asTrouble, String opinion) {
        RsmHiddenTrouble trouble = require(id);
        requireStatus(trouble, TroubleStatus.PENDING_AUDIT, "只有待审核的隐患可以审核");
        UserDTO operator = SecurityUtils.requireUser();
        int to = asTrouble ? TroubleStatus.PENDING_ASSIGN : TroubleStatus.CLOSED;

        RsmHiddenTrouble update = new RsmHiddenTrouble();
        update.setId(id);
        update.setStatus(to);
        update.setAuditor(displayName(operator));
        update.setAuditTime(LocalDateTime.now(clock));
        update.setAuditOpinion(StrUtil.blankToDefault(opinion, asTrouble ? "确认为隐患" : "误报，关闭"));
        if (!asTrouble) {
            update.setCloseType(TroubleStatus.CLOSE_TYPE_FALSE_ALARM);
            update.setCloseTime(LocalDateTime.now(clock));
        }
        update.setUpdateTime(LocalDateTime.now(clock));
        troubleMapper.updateById(update);
        writeRecord(id, "AUDIT", TroubleStatus.PENDING_AUDIT, to, operator, update.getAuditOpinion(), null);
        return detail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result assign(Long id, Long handlerId, Integer deadlineDays, String opinion) {
        RsmHiddenTrouble trouble = require(id);
        requireStatus(trouble, TroubleStatus.PENDING_ASSIGN, "只有待指派的隐患可以指派");
        RsmUser handler = handlerId == null ? null : userMapper.selectById(handlerId);
        if (handler == null) {
            throw BusinessException.badRequest("整改人不存在");
        }
        UserDTO operator = SecurityUtils.requireUser();
        int days = deadlineDays == null || deadlineDays <= 0 ? 3 : deadlineDays;
        LocalDateTime deadline = LocalDate.now(clock).plusDays(days).atTime(LocalTime.of(18, 0));

        RsmHiddenTrouble update = new RsmHiddenTrouble();
        update.setId(id);
        update.setStatus(TroubleStatus.RECTIFYING);
        update.setHandlerId(handler.getId());
        update.setHandlerName(displayNameOf(handler));
        update.setDeadline(deadline);
        update.setUpdateTime(LocalDateTime.now(clock));
        troubleMapper.updateById(update);
        writeRecord(id, "ASSIGN", TroubleStatus.PENDING_ASSIGN, TroubleStatus.RECTIFYING, operator,
                StrUtil.blankToDefault(opinion, "指派给 " + displayNameOf(handler) + "，期限 " + days + " 天"), null);
        return detail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result rectify(Long id, String desc, String imgPath) {
        RsmHiddenTrouble trouble = require(id);
        requireStatus(trouble, TroubleStatus.RECTIFYING, "只有整改中的隐患可以提交整改");
        UserDTO operator = SecurityUtils.requireUser();
        if (StrUtil.isBlank(desc) && StrUtil.isBlank(imgPath)) {
            throw BusinessException.badRequest("请填写整改描述或上传整改照片");
        }
        RsmHiddenTrouble update = new RsmHiddenTrouble();
        update.setId(id);
        update.setStatus(TroubleStatus.PENDING_REVIEW);
        update.setRectifyDesc(desc);
        update.setHandleImgPath(imgPath);
        update.setRectifyTime(LocalDateTime.now(clock));
        update.setUpdateTime(LocalDateTime.now(clock));
        troubleMapper.updateById(update);
        writeRecord(id, "RECTIFY", TroubleStatus.RECTIFYING, TroubleStatus.PENDING_REVIEW, operator,
                StrUtil.blankToDefault(desc, "已整改，待复查"), imgPath);
        return detail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result review(Long id, boolean pass, String opinion) {
        RsmHiddenTrouble trouble = require(id);
        requireStatus(trouble, TroubleStatus.PENDING_REVIEW, "只有待复查的隐患可以复查");
        UserDTO operator = SecurityUtils.requireUser();
        int to = pass ? TroubleStatus.CLOSED : TroubleStatus.RECTIFYING;

        RsmHiddenTrouble update = new RsmHiddenTrouble();
        update.setId(id);
        update.setStatus(to);
        update.setReviewer(displayName(operator));
        update.setReviewTime(LocalDateTime.now(clock));
        update.setReviewOpinion(StrUtil.blankToDefault(opinion, pass ? "复查通过" : "复查不通过，退回整改"));
        if (pass) {
            update.setCloseType(TroubleStatus.CLOSE_TYPE_RECTIFIED);
            update.setCloseTime(LocalDateTime.now(clock));
        }
        update.setUpdateTime(LocalDateTime.now(clock));
        troubleMapper.updateById(update);
        writeRecord(id, pass ? "REVIEW" : "RECTIFY", TroubleStatus.PENDING_REVIEW, to, operator,
                update.getReviewOpinion(), null);
        return detail(id);
    }

    @Override
    public Result mine() {
        Long me = SecurityUtils.currentUserId();
        return Result.ok(troubleMapper.selectList(new LambdaQueryWrapper<RsmHiddenTrouble>()
                .eq(RsmHiddenTrouble::getHandlerId, me)
                .in(RsmHiddenTrouble::getStatus, TroubleStatus.RECTIFYING, TroubleStatus.PENDING_REVIEW)
                .orderByAsc(RsmHiddenTrouble::getDeadline)));
    }

    @Override
    public long countOverdue(LocalDate today) {
        return troubleMapper.selectCount(new LambdaQueryWrapper<RsmHiddenTrouble>()
                .lt(RsmHiddenTrouble::getDeadline, LocalDateTime.now(clock))
                .in(RsmHiddenTrouble::getStatus,
                        TroubleStatus.PENDING_ASSIGN, TroubleStatus.RECTIFYING, TroubleStatus.PENDING_REVIEW));
    }

    private RsmHiddenTrouble require(Long id) {
        RsmHiddenTrouble trouble = id == null ? null : troubleMapper.selectById(id);
        if (trouble == null) {
            throw BusinessException.notFound("隐患不存在");
        }
        return trouble;
    }

    private void requireStatus(RsmHiddenTrouble trouble, int expected, String message) {
        if (trouble.getStatus() == null || trouble.getStatus() != expected) {
            throw BusinessException.conflict(message + "（当前状态：" + TroubleStatus.label(trouble.getStatus()) + "）");
        }
    }

    private void writeRecord(Long troubleId, String action, Integer from, Integer to,
                             UserDTO operator, String opinion, String imgPath) {
        RsmHiddenTroubleRecord record = new RsmHiddenTroubleRecord();
        record.setTroubleId(troubleId);
        record.setAction(action);
        record.setFromStatus(from);
        record.setToStatus(to);
        record.setOperatorId(operator == null ? null : operator.getId());
        record.setOperatorName(operator == null ? null : displayName(operator));
        record.setOpinion(opinion);
        record.setImgPath(imgPath);
        record.setCreateTime(LocalDateTime.now(clock));
        recordMapper.insert(record);
    }

    private String displayName(UserDTO user) {
        return user.getNickName() != null ? user.getNickName() : user.getUsername();
    }

    private String displayNameOf(RsmUser user) {
        return user.getNickName() != null ? user.getNickName() : user.getUsername();
    }

    private String limit(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}

package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.dto.SnapshotSubmitForm;
import com.rc.domain.dto.UserDTO;
import com.rc.domain.entity.RsmSnapshot;
import com.rc.mapper.RsmSnapshotMapper;
import com.rc.security.SecurityUtils;
import com.rc.service.HiddenTroubleService;
import com.rc.service.SnapshotService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 随手拍：零门槛上报 → 统一审核池 → 定性为隐患或非隐患（BL-05）。
 *
 * <p>定性为隐患时先 CAS 把 status 从 0 改到 1，再建隐患并回填 troubleId，
 * 所以重复点击不会生成两条隐患。</p>
 */
@Service
public class SnapshotServiceImpl implements SnapshotService {

    private final RsmSnapshotMapper snapshotMapper;
    private final HiddenTroubleService troubleService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public SnapshotServiceImpl(RsmSnapshotMapper snapshotMapper,
                               HiddenTroubleService troubleService,
                               ObjectMapper objectMapper,
                               Clock clock) {
        this.snapshotMapper = snapshotMapper;
        this.troubleService = troubleService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    public Result page(long pageNumber, long pageSize, Integer status) {
        Page<RsmSnapshot> page = snapshotMapper.selectPage(new Page<>(pageNumber, pageSize),
                new LambdaQueryWrapper<RsmSnapshot>()
                        .eq(status != null, RsmSnapshot::getStatus, status)
                        .orderByDesc(RsmSnapshot::getId));
        return Result.page(page.getRecords(), page.getTotal());
    }

    @Override
    public Result detail(Long id) {
        return Result.ok(require(id));
    }

    @Override
    public Result submit(SnapshotSubmitForm form) {
        if (form == null || StrUtil.isBlank(form.getImgPath())) {
            throw BusinessException.badRequest("随手拍必须拍照");
        }
        if (StrUtil.isBlank(form.getDesc())) {
            throw BusinessException.badRequest("请用一句话描述问题");
        }
        UserDTO operator = SecurityUtils.requireUser();

        RsmSnapshot snapshot = new RsmSnapshot();
        snapshot.setQuestionTitle(limit(form.getDesc(), 64));
        snapshot.setQuestionDesc(form.getDesc());
        snapshot.setCreatorId(operator.getId());
        snapshot.setCreatorName(displayName(operator));
        snapshot.setPhone(operator.getPhone());
        snapshot.setImgPath(form.getImgPath());
        snapshot.setLocation(form.getLocation());
        snapshot.setLongitude(form.getLongitude());
        snapshot.setLatitude(form.getLatitude());
        snapshot.setPhotoMeta(toJson(form));
        snapshot.setStatus(0);
        snapshot.setCreateTime(LocalDateTime.now(clock));
        snapshot.setUpdateTime(LocalDateTime.now(clock));
        snapshotMapper.insert(snapshot);
        return Result.ok(snapshot);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result review(Long id, boolean asTrouble, String reply) {
        RsmSnapshot snapshot = require(id);
        UserDTO operator = SecurityUtils.requireUser();
        LocalDateTime now = LocalDateTime.now(clock);

        // CAS：0 → 1，重复审核直接拒绝
        int rows = snapshotMapper.update(null, new LambdaUpdateWrapper<RsmSnapshot>()
                .set(RsmSnapshot::getStatus, 1)
                .set(RsmSnapshot::getProperty, asTrouble ? 0 : 1)
                .set(RsmSnapshot::getHandler, displayName(operator))
                .set(RsmSnapshot::getApprovalReply, StrUtil.blankToDefault(reply,
                        asTrouble ? "定性为隐患" : "非隐患，无需处理"))
                .set(RsmSnapshot::getHandlerTime, now)
                .set(RsmSnapshot::getUpdateTime, now)
                .eq(RsmSnapshot::getId, id)
                .eq(RsmSnapshot::getStatus, 0));
        if (rows == 0) {
            throw BusinessException.conflict("该随手拍已审核，不能重复定性");
        }

        if (asTrouble) {
            Long troubleId = troubleService.createFromSnapshot(
                    snapshot.getId(),
                    snapshot.getQuestionTitle(),
                    snapshot.getQuestionDesc(),
                    snapshot.getImgPath(),
                    snapshot.getPhotoMeta(),
                    snapshot.getLocation(),
                    snapshot.getCreatorId(),
                    snapshot.getCreatorName());
            RsmSnapshot link = new RsmSnapshot();
            link.setId(id);
            link.setTroubleId(troubleId);
            link.setUpdateTime(now);
            snapshotMapper.updateById(link);
        }
        return Result.ok(require(id));
    }

    private RsmSnapshot require(Long id) {
        RsmSnapshot snapshot = id == null ? null : snapshotMapper.selectById(id);
        if (snapshot == null) {
            throw BusinessException.notFound("随手拍记录不存在");
        }
        return snapshot;
    }

    private String toJson(SnapshotSubmitForm form) {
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

    private String limit(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}

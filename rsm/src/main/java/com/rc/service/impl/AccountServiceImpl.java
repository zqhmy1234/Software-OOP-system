package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.dto.BindEmployeeForm;
import com.rc.domain.dto.ChangePasswordForm;
import com.rc.domain.dto.LoginVO;
import com.rc.domain.dto.ProfileUpdateForm;
import com.rc.domain.dto.RolePermissionVO;
import com.rc.domain.dto.TodoVO;
import com.rc.domain.dto.UserDTO;
import com.rc.domain.entity.RsmHiddenTrouble;
import com.rc.domain.entity.RsmPatrolList;
import com.rc.domain.entity.RsmSnapshot;
import com.rc.domain.entity.RsmTask;
import com.rc.domain.entity.RsmUser;
import com.rc.domain.entity.RsmUserWechat;
import com.rc.domain.enums.RoleCode;
import com.rc.domain.enums.TroubleStatus;
import com.rc.mapper.RsmHiddenTroubleMapper;
import com.rc.mapper.RsmPatrolListMapper;
import com.rc.mapper.RsmSnapshotMapper;
import com.rc.mapper.RsmTaskMapper;
import com.rc.mapper.RsmUserMapper;
import com.rc.mapper.RsmUserWechatMapper;
import com.rc.security.JwtTokenProvider;
import com.rc.security.SecurityUtils;
import com.rc.security.TokenStore;
import com.rc.service.AccountService;
import com.rc.service.PatrolService;
import com.rc.service.SmsCodeStore;
import com.rc.service.WeChatService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 账户与权限实现。
 *
 * <p>在 MVP 的账号密码体系上补齐原项目（参考系统）的账户能力：微信登录、员工账号绑定、
 * 短信验证码、资料/密码修改、用户搜索、今日待办与权限数据；令牌仍走 MVP 的
 * {@link TokenStore} + {@link JwtTokenProvider}，登录后与账号密码登录拿到的是同一种 token。</p>
 */
@Service
public class AccountServiceImpl implements AccountService {

    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final int PASSWORD_MIN = 6;
    private static final int PASSWORD_MAX = 32;

    private final RsmUserMapper userMapper;
    private final RsmUserWechatMapper wechatMapper;
    private final RsmPatrolListMapper patrolListMapper;
    private final RsmHiddenTroubleMapper troubleMapper;
    private final RsmSnapshotMapper snapshotMapper;
    private final RsmTaskMapper taskMapper;
    private final PasswordEncoder passwordEncoder;
    private final WeChatService weChatService;
    private final SmsCodeStore smsCodeStore;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenStore tokenStore;
    private final PatrolService patrolService;
    private final Clock clock;

    public AccountServiceImpl(RsmUserMapper userMapper,
                              RsmUserWechatMapper wechatMapper,
                              RsmPatrolListMapper patrolListMapper,
                              RsmHiddenTroubleMapper troubleMapper,
                              RsmSnapshotMapper snapshotMapper,
                              RsmTaskMapper taskMapper,
                              PasswordEncoder passwordEncoder,
                              WeChatService weChatService,
                              SmsCodeStore smsCodeStore,
                              JwtTokenProvider jwtTokenProvider,
                              TokenStore tokenStore,
                              PatrolService patrolService,
                              Clock clock) {
        this.userMapper = userMapper;
        this.wechatMapper = wechatMapper;
        this.patrolListMapper = patrolListMapper;
        this.troubleMapper = troubleMapper;
        this.snapshotMapper = snapshotMapper;
        this.taskMapper = taskMapper;
        this.passwordEncoder = passwordEncoder;
        this.weChatService = weChatService;
        this.smsCodeStore = smsCodeStore;
        this.jwtTokenProvider = jwtTokenProvider;
        this.tokenStore = tokenStore;
        this.patrolService = patrolService;
        this.clock = clock;
    }

    /* ---------------- 微信登录与绑定 ---------------- */

    @Override
    public LoginVO loginByWeChat(String code) {
        String openId = weChatService.openIdOf(code);
        RsmUserWechat bind = wechatMapper.selectOne(new LambdaQueryWrapper<RsmUserWechat>()
                .eq(RsmUserWechat::getOpenId, openId));
        if (bind == null) {
            throw new BusinessException(BusinessException.Code.FORBIDDEN, "该微信尚未绑定员工账号，请先绑定");
        }
        RsmUser user = userMapper.selectById(bind.getUserId());
        if (user == null) {
            throw new BusinessException(BusinessException.Code.FORBIDDEN, "绑定关系已失效，请重新绑定");
        }
        if (user.getStatus() != null && user.getStatus() == 1) {
            throw new BusinessException(BusinessException.Code.FORBIDDEN, "账号已停用");
        }
        UserDTO dto = UserDTO.from(user, roleLabel(user.getRoleCode()));
        String token = jwtTokenProvider.create(user.getId());
        tokenStore.save(token, dto, jwtTokenProvider.ttl());
        return new LoginVO(token, dto);
    }

    @Override
    public UserDTO bindEmployeeAccount(BindEmployeeForm form) {
        if (form == null || StrUtil.isBlank(form.getUserName()) || StrUtil.isBlank(form.getPassword())
                || StrUtil.isBlank(form.getCode())) {
            throw BusinessException.badRequest("请填写员工账号、密码并携带微信 code");
        }
        String openId = weChatService.openIdOf(form.getCode());
        RsmUserWechat bound = wechatMapper.selectOne(new LambdaQueryWrapper<RsmUserWechat>()
                .eq(RsmUserWechat::getOpenId, openId));
        if (bound != null) {
            throw BusinessException.conflict("该微信已绑定员工账号，请直接登录");
        }
        RsmUser user = userMapper.selectOne(new LambdaQueryWrapper<RsmUser>()
                .eq(RsmUser::getUsername, form.getUserName().trim()));
        if (user == null) {
            throw BusinessException.badRequest("员工账号不存在");
        }
        if (user.getStatus() != null && user.getStatus() == 1) {
            throw BusinessException.badRequest("账号已停用");
        }
        if (!passwordEncoder.matches(form.getPassword(), user.getPassword())) {
            throw BusinessException.badRequest("密码错误");
        }
        Long boundCount = wechatMapper.selectCount(new LambdaQueryWrapper<RsmUserWechat>()
                .eq(RsmUserWechat::getUserId, user.getId()));
        if (boundCount != null && boundCount > 0) {
            throw BusinessException.conflict("该员工账号已绑定其他微信");
        }

        RsmUserWechat binding = new RsmUserWechat();
        binding.setUserId(user.getId());
        binding.setOpenId(openId);
        binding.setCreateTime(LocalDateTime.now(clock));
        binding.setUpdateTime(LocalDateTime.now(clock));
        wechatMapper.insert(binding);
        return UserDTO.from(user, roleLabel(user.getRoleCode()));
    }

    /* ---------------- 短信验证码 ---------------- */

    @Override
    public Result sendSmsCode(String phoneNumber) {
        if (StrUtil.isBlank(phoneNumber)) {
            throw BusinessException.badRequest("请输入手机号");
        }
        if (!PHONE.matcher(phoneNumber).matches()) {
            throw BusinessException.badRequest("手机号格式错误");
        }
        String code = smsCodeStore.issue(phoneNumber.trim());
        // 与参考系统一致：演示环境不接短信平台，直接把验证码返回给前端
        return Result.ok("验证码已发送（演示环境直接返回）", (Object) code);
    }

    @Override
    public Result verifySmsCode(String phoneNumber, String code) {
        if (StrUtil.isBlank(code)) {
            throw BusinessException.badRequest("验证码为空");
        }
        if (StrUtil.isBlank(phoneNumber) || !PHONE.matcher(phoneNumber).matches()) {
            throw BusinessException.badRequest("手机号格式错误");
        }
        if (!smsCodeStore.verify(phoneNumber.trim(), code.trim())) {
            throw BusinessException.badRequest("验证码错误或已过期");
        }
        return Result.ok("验证通过", (Object) "验证通过");
    }

    /* ---------------- 资料与密码 ---------------- */

    @Override
    public UserDTO updateProfile(ProfileUpdateForm form) {
        if (form == null) {
            throw BusinessException.badRequest("没有要修改的内容");
        }
        UserDTO current = SecurityUtils.requireUser();
        RsmUser user = userMapper.selectById(current.getId());
        if (user == null) {
            throw BusinessException.notFound("用户不存在");
        }
        RsmUser update = new RsmUser();
        update.setId(user.getId());
        boolean changed = false;
        if (StrUtil.isNotBlank(form.getNickName())) {
            update.setNickName(form.getNickName().trim());
            user.setNickName(update.getNickName());
            changed = true;
        }
        if (StrUtil.isNotBlank(form.getPhone())) {
            String phone = form.getPhone().trim();
            if (!PHONE.matcher(phone).matches()) {
                throw BusinessException.badRequest("手机号格式错误");
            }
            update.setPhone(phone);
            user.setPhone(phone);
            changed = true;
        }
        if (!changed) {
            throw BusinessException.badRequest("没有要修改的内容");
        }
        update.setUpdateTime(LocalDateTime.now(clock));
        userMapper.updateById(update);

        // 当前会话里存的是同一个 UserDTO 对象，顺带更新，避免 /me 读到旧资料
        current.setNickName(user.getNickName());
        current.setPhone(user.getPhone());
        return current;
    }

    @Override
    public void changePassword(ChangePasswordForm form) {
        if (form == null || StrUtil.isBlank(form.getOldPassword()) || StrUtil.isBlank(form.getNewPassword())) {
            throw BusinessException.badRequest("请填写旧密码和新密码");
        }
        String newPassword = form.getNewPassword();
        if (newPassword.length() < PASSWORD_MIN || newPassword.length() > PASSWORD_MAX) {
            throw BusinessException.badRequest("新密码长度需在 " + PASSWORD_MIN + "~" + PASSWORD_MAX + " 位之间");
        }
        Long userId = SecurityUtils.currentUserId();
        RsmUser user = userMapper.selectById(userId);
        if (user == null) {
            throw BusinessException.notFound("用户不存在");
        }
        if (!passwordEncoder.matches(form.getOldPassword(), user.getPassword())) {
            throw BusinessException.badRequest("旧密码错误");
        }
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw BusinessException.badRequest("新密码不能与旧密码相同");
        }
        RsmUser update = new RsmUser();
        update.setId(userId);
        update.setPassword(passwordEncoder.encode(newPassword));
        update.setUpdateTime(LocalDateTime.now(clock));
        userMapper.updateById(update);
    }

    /* ---------------- 查询 ---------------- */

    @Override
    public Result searchUsers(String keyword) {
        LambdaQueryWrapper<RsmUser> query = new LambdaQueryWrapper<RsmUser>()
                .eq(RsmUser::getStatus, 0)
                .orderByAsc(RsmUser::getId)
                .last("limit 50");
        if (StrUtil.isNotBlank(keyword)) {
            String kw = keyword.trim();
            query.and(w -> w.like(RsmUser::getNickName, kw)
                    .or().like(RsmUser::getUsername, kw)
                    .or().like(RsmUser::getPhone, kw));
        }
        List<UserDTO> users = userMapper.selectList(query).stream()
                .map(u -> UserDTO.from(u, roleLabel(u.getRoleCode())))
                .toList();
        return Result.ok(users);
    }

    @Override
    public Result todo() {
        UserDTO me = SecurityUtils.requireUser();
        patrolService.refreshOverdue();
        LocalDate today = LocalDate.now(clock);

        boolean approver = RoleCode.ADMIN.name().equals(me.getRoleCode())
                || RoleCode.SUPERVISOR.name().equals(me.getRoleCode());

        // 今日未完成清单：指派给我的 + 尚未指派负责人的
        long patrol = patrolListMapper.selectCount(new LambdaQueryWrapper<RsmPatrolList>()
                .eq(RsmPatrolList::getDelFlag, 0)
                .eq(RsmPatrolList::getListDate, today)
                .eq(RsmPatrolList::getStatus, 0)
                .and(w -> w.eq(RsmPatrolList::getPrincipalId, me.getId()).or().isNull(RsmPatrolList::getPrincipalId)));

        // 我负责整改、尚未闭环的隐患
        long hiddenHandle = troubleMapper.selectCount(new LambdaQueryWrapper<RsmHiddenTrouble>()
                .eq(RsmHiddenTrouble::getHandlerId, me.getId())
                .in(RsmHiddenTrouble::getStatus, TroubleStatus.RECTIFYING, TroubleStatus.PENDING_REVIEW));

        long snapshotApproval = 0;
        long taskApproval = 0;
        if (approver) {
            snapshotApproval = snapshotMapper.selectCount(new LambdaQueryWrapper<RsmSnapshot>()
                    .eq(RsmSnapshot::getStatus, 0));
            taskApproval = taskMapper.selectCount(new LambdaQueryWrapper<RsmTask>()
                    .eq(RsmTask::getApprovalStatus, 0));
        }

        TodoVO vo = new TodoVO();
        vo.setPatrol(patrol);
        vo.setHiddenHandle(hiddenHandle);
        vo.setSnapshotApproval(snapshotApproval);
        vo.setTaskApproval(taskApproval);
        vo.setTotal(patrol + hiddenHandle + snapshotApproval + taskApproval);
        return Result.ok(vo);
    }

    /* ---------------- 权限数据 ---------------- */

    @Override
    public Result permissions() {
        UserDTO me = SecurityUtils.requireUser();
        RoleCode role = parseRole(me.getRoleCode());
        return Result.ok(RolePermissionVO.from(role));
    }

    @Override
    public Result roles() {
        return Result.ok(Arrays.stream(RoleCode.values()).map(RolePermissionVO::from).toList());
    }

    private RoleCode parseRole(String roleCode) {
        try {
            return RoleCode.valueOf(roleCode);
        } catch (Exception e) {
            throw new BusinessException(BusinessException.Code.SERVER_ERROR, "未知角色：" + roleCode);
        }
    }

    private String roleLabel(String roleCode) {
        try {
            return RoleCode.valueOf(roleCode).label();
        } catch (IllegalArgumentException e) {
            return roleCode;
        }
    }
}

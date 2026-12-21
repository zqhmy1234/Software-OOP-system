package com.rc.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rc.common.Result;
import com.rc.domain.dto.TaskVO;
import com.rc.domain.dto.UserDTO;
import com.rc.domain.entity.RsmTask;
import com.rc.domain.entity.RsmUser;
import com.rc.mapper.RsmTaskMapper;
import com.rc.mapper.RsmUserMapper;
import com.rc.service.TaskService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * 演示数据：库里没有作业时，通过真实业务逻辑造几条作业，顺带验证
 * "审批 → 自动生成清单" 这条链路是通的。
 *
 * <p>只在 {@code rsm.demo-data=true}（默认）且 {@code rsm_task} 为空时执行一次。
 * 作业/清单都走 {@link TaskService}，不是直接 INSERT，所以启动后如果生成失败会立刻暴露。</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "rsm.demo-data", havingValue = "true", matchIfMissing = true)
public class DemoDataInitializer implements ApplicationRunner {

    private final RsmTaskMapper taskMapper;
    private final RsmUserMapper userMapper;
    private final TaskService taskService;
    private final Clock clock;

    public DemoDataInitializer(RsmTaskMapper taskMapper,
                               RsmUserMapper userMapper,
                               TaskService taskService,
                               Clock clock) {
        this.taskMapper = taskMapper;
        this.userMapper = userMapper;
        this.taskService = taskService;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        long existing = taskMapper.selectCount(new LambdaQueryWrapper<>());
        if (existing > 0) {
            return;
        }
        RsmUser admin = userMapper.selectOne(new LambdaQueryWrapper<RsmUser>()
                .eq(RsmUser::getUsername, "admin"));
        if (admin == null) {
            log.warn("未找到种子账号，跳过演示数据初始化（请先执行 mysql_init/02_seed.sql）");
            return;
        }

        LocalDate today = LocalDate.now(clock);
        asUser(UserDTO.from(admin, "管理员"), () -> seedTasks(today));
        log.info("演示数据初始化完成，作业共 {} 条", taskMapper.selectCount(new LambdaQueryWrapper<>()));
    }

    private void seedTasks(LocalDate today) {
        // B 级：创建即自动通过，并生成当日清单
        RsmTask b = new RsmTask();
        b.setTaskName("二号采区顶板支护");
        b.setTypeName("支护作业");
        b.setDeptName("采煤一班");
        b.setTaskDate(today);
        b.setStartTime(today.atTime(8, 0));
        b.setEndTime(today.atTime(16, 0));
        b.setRiskId(2L);
        b.setMandateHolder("赵师傅");
        b.setTaskDesc("回风巷 300m 段补打支柱");
        taskService.create(b);

        // A 级：待审批 → 主管审批通过后才生成
        RsmTask a = new RsmTask();
        a.setTaskName("主井绞车提升作业");
        a.setTypeName("提升作业");
        a.setDeptName("机电班");
        a.setTaskDate(today);
        a.setStartTime(today.atTime(9, 0));
        a.setEndTime(today.atTime(12, 0));
        a.setRiskId(1L);
        a.setMandateHolder("王工");
        a.setTaskDesc("主井物料提升");
        Long aId = taskIdOf(taskService.create(a));
        if (aId != null) {
            taskService.approve(aId, "风险措施已落实，同意作业");
        } else {
            log.warn("A 级演示作业创建失败，未执行审批");
        }

        // 昨日 C 级：用于演示"清单已过期"
        LocalDate yesterday = today.minusDays(1);
        RsmTask c = new RsmTask();
        c.setTaskName("井下电气检修");
        c.setTypeName("检修作业");
        c.setDeptName("机电班");
        c.setTaskDate(yesterday);
        c.setStartTime(yesterday.atTime(14, 0));
        c.setEndTime(yesterday.atTime(18, 0));
        c.setRiskId(3L);
        c.setMandateHolder("王工");
        c.setTaskDesc("中央变电所年度检修");
        taskService.create(c);
    }

    private Long taskIdOf(Result result) {
        if (result != null && result.getData() instanceof TaskVO vo) {
            return vo.getId();
        }
        return null;
    }

    /**
     * 没有 HTTP 请求时临时放一个操作人，让业务服务里的 SecurityUtils 正常工作。
     */
    private static void asUser(UserDTO user, Runnable action) {
        var authentication = new UsernamePasswordAuthenticationToken(user, null, java.util.List.of());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        try {
            action.run();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}

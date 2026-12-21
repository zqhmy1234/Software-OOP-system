package com.rc.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rc.common.BusinessException;
import com.rc.common.Result;
import com.rc.domain.dto.UserDTO;
import com.rc.domain.entity.RsmPatrolList;
import com.rc.domain.entity.RsmTask;
import com.rc.domain.enums.RoleCode;
import com.rc.mapper.RsmPatrolListMapper;
import com.rc.mapper.RsmTaskMapper;
import com.rc.security.SecurityUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;

/**
 * 删除作业（参考系统 RsmTaskController 的 DELETE /api/mp/tasks/{id}）。
 *
 * <p>只有尚未通过审批、且没有生成过巡查清单的作业才能删除，避免删出"悬空的清单"。
 * 有 task:audit 权限的人（管理员/隐患主管）可删任意未通过的作业；其他人只能删自己创建的。</p>
 */
@RestController
@RequestMapping("/api/mp")
public class TaskDeleteController {

    private final RsmTaskMapper taskMapper;
    private final RsmPatrolListMapper patrolListMapper;

    public TaskDeleteController(RsmTaskMapper taskMapper, RsmPatrolListMapper patrolListMapper) {
        this.taskMapper = taskMapper;
        this.patrolListMapper = patrolListMapper;
    }

    @DeleteMapping("/tasks/{id}")
    @PreAuthorize("hasAnyAuthority('task:add','task:audit')")
    public Result deleteTask(@PathVariable("id") Long id) {
        RsmTask task = id == null ? null : taskMapper.selectById(id);
        if (task == null) {
            throw BusinessException.notFound("作业不存在");
        }
        UserDTO operator = SecurityUtils.requireUser();
        if (!canAudit(operator) && !operator.getUsername().equals(task.getCreateBy())) {
            throw BusinessException.forbidden("只能删除自己创建的作业");
        }
        if (task.getApprovalStatus() != null && task.getApprovalStatus() == 1) {
            throw BusinessException.conflict("已通过审批的作业不能删除");
        }
        Long lists = patrolListMapper.selectCount(new LambdaQueryWrapper<RsmPatrolList>()
                .eq(RsmPatrolList::getTaskId, id));
        if (lists != null && lists > 0) {
            throw BusinessException.conflict("该作业已生成巡查清单，不能删除");
        }
        taskMapper.deleteById(id);
        return Result.ok("删除成功", (Object) id);
    }

    private boolean canAudit(UserDTO user) {
        try {
            return Arrays.asList(RoleCode.valueOf(user.getRoleCode()).authorities()).contains("task:audit");
        } catch (Exception e) {
            return false;
        }
    }
}

package com.rc.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rc.domain.dto.UnverifiedRiskVO;
import org.apache.ibatis.annotations.Param;

/**
 * 巡查查询专用 SQL（XML 在 resources/mapper/PatrolQueryMapper.xml）。
 */
public interface PatrolQueryMapper {

    /** 待查项分页：关联巡检项（实时状态）、巡查点名称、风险名称。 */
    IPage<UnverifiedRiskVO> pageUnverifiedRisks(Page<UnverifiedRiskVO> page,
                                                @Param("checklistId") Long checklistId,
                                                @Param("taskId") Long taskId,
                                                @Param("pointId") Long pointId,
                                                @Param("status") Integer status,
                                                @Param("keyword") String keyword);

    /** 待查项详情（同一条 SQL，按 id）。 */
    UnverifiedRiskVO getUnverifiedRisk(@Param("id") Long id);
}

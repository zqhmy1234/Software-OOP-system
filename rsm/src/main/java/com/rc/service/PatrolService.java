package com.rc.service;

import com.rc.common.Result;

import java.time.LocalDate;

public interface PatrolService {

    /** 清单分页；查询前会惰性刷新过期状态。 */
    Result pageLists(long pageNumber, long pageSize, LocalDate listDate, Integer status);

    /** 今日清单（移动端首页）。 */
    Result todayLists();

    /** 清单详情：清单 + 巡检项。 */
    Result listDetail(Long listId);

    /** 扫码：返回巡查点 + 今日该点位下的巡检项。 */
    Result scan(String code);

    /** 把已过截止时间且未完成的清单置为"已过期"。 */
    int refreshOverdue();
}

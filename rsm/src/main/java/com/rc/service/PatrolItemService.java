package com.rc.service;

import com.rc.common.Result;
import com.rc.domain.dto.ItemSubmitForm;

import java.util.List;

public interface PatrolItemService {

    /** 逐项提交：必须带图片；发现隐患时自动建隐患单。 */
    Result submit(Long itemId, ItemSubmitForm form);

    /** 离线批量同步：按 clientSubmitId 幂等，逐条返回结果。 */
    Result sync(List<ItemSubmitForm> forms);
}

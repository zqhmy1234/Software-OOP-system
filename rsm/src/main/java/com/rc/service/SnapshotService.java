package com.rc.service;

import com.rc.common.Result;
import com.rc.domain.dto.SnapshotSubmitForm;

public interface SnapshotService {

    Result page(long pageNumber, long pageSize, Integer status);

    Result detail(Long id);

    Result submit(SnapshotSubmitForm form);

    /**
     * 审核定性。
     *
     * @param asTrouble true 定性为隐患（自动建隐患单），false 非隐患
     */
    Result review(Long id, boolean asTrouble, String reply);
}

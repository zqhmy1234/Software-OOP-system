package com.rc.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.rc.common.BusinessException;
import com.rc.service.WeChatService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 微信 code2Session。
 *
 * <p>接口地址与参考系统的 {@code WeiChatUtil} 一致；AppID/AppSecret 从环境变量读取，
 * 绝不写进代码。没有配置 AppID 时进入本地模拟模式，让微信登录/绑定链路也能在本机跑通。</p>
 */
@Service
public class WeChatServiceImpl implements WeChatService {

    private static final String CODE2SESSION =
            "https://api.weixin.qq.com/sns/jscode2session?grant_type=authorization_code";
    private static final int TIMEOUT_MS = 5000;

    private final String appId;
    private final String appSecret;

    public WeChatServiceImpl(@Value("${RSM_WECHAT_APP_ID:}") String appId,
                             @Value("${RSM_WECHAT_APP_SECRET:}") String appSecret) {
        this.appId = appId;
        this.appSecret = appSecret;
    }

    @Override
    public String openIdOf(String code) {
        if (StrUtil.isBlank(code)) {
            throw BusinessException.badRequest("缺少微信登录 code");
        }
        if (!realMode()) {
            // 本地模拟：同一个 code 永远换到同一个 openId，绑定与登录才能对上
            return "mock-" + code.trim();
        }
        String url = CODE2SESSION
                + "&appid=" + appId
                + "&secret=" + appSecret
                + "&js_code=" + URLEncoder.encode(code.trim(), StandardCharsets.UTF_8);
        String body;
        try {
            body = HttpUtil.get(url, TIMEOUT_MS);
        } catch (Exception e) {
            throw new BusinessException(BusinessException.Code.SERVER_ERROR, "调用微信接口失败：" + e.getMessage());
        }
        JSONObject json;
        try {
            json = JSONUtil.parseObj(body);
        } catch (Exception e) {
            throw new BusinessException(BusinessException.Code.SERVER_ERROR, "微信接口返回格式异常");
        }
        String openId = json.getStr("openid");
        if (StrUtil.isBlank(openId)) {
            throw BusinessException.badRequest("无效的微信 code：" + StrUtil.blankToDefault(json.getStr("errmsg"), "未知错误"));
        }
        return openId;
    }

    @Override
    public boolean realMode() {
        return StrUtil.isNotBlank(appId) && StrUtil.isNotBlank(appSecret);
    }
}

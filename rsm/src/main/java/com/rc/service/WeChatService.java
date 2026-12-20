package com.rc.service;

/**
 * 微信小程序 code2Session（对应参考系统的 {@code WeiChatUtil}）。
 */
public interface WeChatService {

    /**
     * 用小程序登录 code 换取 openId。
     *
     * <p>配置了 {@code RSM_WECHAT_APP_ID} / {@code RSM_WECHAT_APP_SECRET} 时调用微信接口；
     * 未配置时走本地模拟模式（{@code mock-<code>}），方便没有 AppID 时联调。</p>
     */
    String openIdOf(String code);

    /** true 表示已配置真实 AppID，走微信接口。 */
    boolean realMode();
}

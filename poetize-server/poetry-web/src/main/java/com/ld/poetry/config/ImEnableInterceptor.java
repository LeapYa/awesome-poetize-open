package com.ld.poetry.config;

import com.ld.poetry.enums.CodeMsg;
import com.ld.poetry.service.CacheService;
import com.ld.poetry.service.SysConfigService;
import com.ld.poetry.utils.JsonUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 聊天室功能开关拦截器。
 *
 * <p>WebSocket 握手已检查 {@code im.enable}，但聊天室相关 HTTP 接口同样需要拦截，
 * 否则关闭聊天室后仍可通过接口直接读取群列表、历史消息等数据。</p>
 */
@Component
@Slf4j
public class ImEnableInterceptor implements HandlerInterceptor {

    private static final String IM_ENABLE_CONFIG_KEY = "im.enable";

    @Autowired
    private CacheService cacheService;

    @Autowired
    private SysConfigService sysConfigService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 放行 CORS 预检请求
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!isImDisabled()) {
            return true;
        }

        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(JsonUtils.toJsonString(
                PoetryResult.fail(CodeMsg.FORBIDDEN.getCode(), "聊天室功能已关闭")));
        return false;
    }

    private boolean isImDisabled() {
        try {
            String cached = cacheService.getCachedSysConfig(IM_ENABLE_CONFIG_KEY);
            if (cached != null) {
                return "false".equalsIgnoreCase(cached);
            }

            String value = sysConfigService.getConfigValueByKey(IM_ENABLE_CONFIG_KEY);
            if (value != null) {
                cacheService.cacheSysConfig(IM_ENABLE_CONFIG_KEY, value);
            }
            return "false".equalsIgnoreCase(value);
        } catch (Exception e) {
            // 配置读取异常时不阻断聊天室，避免缓存故障扩大为功能不可用
            log.warn("读取聊天室开关失败，按开启处理: {}", e.getMessage());
            return false;
        }
    }
}

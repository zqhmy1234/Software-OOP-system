package com.rc.security;

import com.rc.domain.dto.UserDTO;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 取当前登录用户的小工具。
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /** 当前用户；未登录返回 null。 */
    public static UserDTO currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserDTO user)) {
            return null;
        }
        return user;
    }

    /** 当前用户，未登录直接抛 401 语义的异常。 */
    public static UserDTO requireUser() {
        UserDTO user = currentUser();
        if (user == null) {
            throw new com.rc.common.BusinessException(
                    com.rc.common.BusinessException.Code.UNAUTHORIZED, "未登录或登录已失效");
        }
        return user;
    }

    public static Long currentUserId() {
        return requireUser().getId();
    }

    public static String currentUserName() {
        UserDTO user = requireUser();
        return user.getNickName() != null ? user.getNickName() : user.getUsername();
    }
}

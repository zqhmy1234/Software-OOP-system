package com.rc.security;

import com.rc.domain.dto.UserDTO;

/**
 * 当前请求用户的 ThreadLocal 容器。与参考系统同名同语义。
 */
public class UserHolder {

    private static final ThreadLocal<UserDTO> TL = new ThreadLocal<>();

    public static void saveUser(UserDTO user) {
        TL.set(user);
    }

    public static UserDTO getUser() {
        return TL.get();
    }

    public static void removeUser() {
        TL.remove();
    }
}

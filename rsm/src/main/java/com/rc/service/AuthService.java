package com.rc.service;

import com.rc.domain.dto.LoginVO;
import com.rc.domain.dto.UserDTO;

public interface AuthService {

    LoginVO login(String username, String password);

    void logout(String rawAuthorizationHeader);

    UserDTO currentUser();
}

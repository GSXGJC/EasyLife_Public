package com.gsx.business.User.service;

import com.gsx.business.User.dto.LoginDto;
import com.gsx.business.User.dto.RegDto;
import com.gsx.business.User.vo.LoginVo;


public interface UserService {
    LoginVo login(LoginDto loginDto);
    void logout();
    void register(RegDto regDto);
}

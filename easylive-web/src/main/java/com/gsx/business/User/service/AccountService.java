package com.gsx.business.User.service;

import com.gsx.Utils.ResultUtil.Result;
import com.gsx.business.User.dto.LoginDto;
import com.gsx.business.User.dto.RegDto;
import com.gsx.business.User.vo.LoginVo;


public interface AccountService {
    Result<LoginVo> login(LoginDto loginDto);
    Result<Void> logout();
    Result<Void> register(RegDto regDto);
    Result<Void> registerMailCodeSend(RegDto regDto);
}

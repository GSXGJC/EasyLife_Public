package com.gsx.business.User.controller;

import com.gsx.Utils.ResultUtil.Result;
import com.gsx.business.User.dto.LoginDto;
import com.gsx.business.User.dto.RegDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import com.gsx.business.User.service.impl.AccountServiceImpl;
import com.gsx.business.User.vo.LoginVo;

@RestController
public class AccountController {
    private static final Logger log = LoggerFactory.getLogger(AccountController.class);
    AccountServiceImpl userServiceImpl;
    public AccountController(@Autowired AccountServiceImpl userServiceImpl ) {
        this.userServiceImpl = userServiceImpl;
    }

    @PostMapping("/login")
    public Result<LoginVo> login(@RequestBody LoginDto loginDto){
        return userServiceImpl.login(loginDto);
    }

    @PostMapping("/logout")
    public Result<Void> logout(){
        return userServiceImpl.logout();
    }

    @PostMapping("/register")
    public Result<Void> register(@RequestBody RegDto regDto){
        return userServiceImpl.register(regDto);
    }

    @PostMapping("/registerMailCodeSend")
    public Result<Void> registerMailCodeSend(@RequestBody RegDto regDto){
        return userServiceImpl.registerMailCodeSend(regDto);
    }
}

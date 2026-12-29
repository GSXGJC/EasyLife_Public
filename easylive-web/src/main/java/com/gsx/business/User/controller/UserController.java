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
import com.gsx.business.User.service.impl.UserServiceImpl;
import com.gsx.business.User.vo.LoginVo;

@RestController
public class UserController {
    private static final Logger log = LoggerFactory.getLogger(UserController.class);
    UserServiceImpl userServiceImpl;
    public UserController(@Autowired UserServiceImpl userServiceImpl ) {
        this.userServiceImpl = userServiceImpl;
    }

    @PostMapping("/login")
    public Result<LoginVo> login(@RequestBody LoginDto loginDto){
        return userServiceImpl.login(loginDto);
    }

    @PostMapping("/logout")
    public Result logout(){
        return userServiceImpl.logout();
    }

    @PostMapping("/register")
    public Result register(@RequestBody RegDto regDto){
        return userServiceImpl.register(regDto);
    }

    @PostMapping("/registerMailEnsure")
    public Result registerEnsure(@RequestBody RegDto regDto){
        return userServiceImpl.SendRegisterMail(regDto);
    }



}

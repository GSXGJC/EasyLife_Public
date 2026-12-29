package com.gsx.business.User.controller;

import com.gsx.Utils.ResultUtil.Result;
import com.gsx.business.User.dto.LoginDto;
import com.gsx.business.User.dto.RegDto;
import com.gsx.business.User.service.UserService;
import com.gsx.business.User.vo.LoginVo;
import com.gsx.business.User.vo.UserPublicInfoVo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/user/getUserPublicInfo")
    public Result<UserPublicInfoVo> getUserPublicInfo(@RequestParam(defaultValue = "") String userId) {
        return userService.getUserPublicInfo(userId);
    }

    @PostMapping("/login")
    public Result<LoginVo> login(@RequestBody LoginDto loginDto){
        return userService.login(loginDto);
    }

    @PostMapping("/logout")
    public Result<Void> logout(){
        return userService.logout();
    }

    @PostMapping("/register")
    public Result<Void> register(@RequestBody RegDto regDto){
        return userService.register(regDto);
    }

    @PostMapping("/registerMailEnsure")
    public Result<Void> registerEnsure(@RequestBody RegDto regDto){
        return userService.SendRegisterMail(regDto);
    }
}

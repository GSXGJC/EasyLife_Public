package com.gsx.business.User.service.impl;

import com.gsx.Utils.JwtUtil;
import com.gsx.Utils.RedisUtil;
import com.gsx.Utils.ResultUtil.Result;
import com.gsx.Utils.ResultUtil.ResultCode;
import com.gsx.business.User.dto.LoginDto;
import com.gsx.business.User.dto.RegDto;
import com.gsx.business.User.entity.User;
import com.gsx.handler.ExceptionHandler.ServiceException;
import com.gsx.handler.RabbitMQ.RabbitMQProducer;
import com.gsx.handler.UserHolder;
import com.gsx.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import com.gsx.business.User.service.UserService;
import com.gsx.business.User.vo.LoginVo;
import com.gsx.business.User.vo.UserPublicInfoVo;
import org.springframework.dao.DuplicateKeyException;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

@Service
public class UserServiceImpl implements UserService {

    private static final String EXCHANGE = "Exchange1";
    private static final String ROUTING_KEY = "emailCode";
    private final BCryptPasswordEncoder bcryptPasswordEncoder = new BCryptPasswordEncoder();
    private final RabbitMQProducer mqProducer;
    RedisUtil redisUtil;
    UserMapper userMapper;
    JwtUtil jwtUtil;

    UserServiceImpl(@Autowired UserMapper userMapper , @Autowired JwtUtil jwtUtil, RedisUtil redisUtil, RabbitMQProducer mqProducer){
        this.jwtUtil = jwtUtil;
        this.userMapper = userMapper;
        this.redisUtil = redisUtil;
        this.mqProducer = mqProducer;
    }

    @Override
    public Result<UserPublicInfoVo> getUserPublicInfo(String userId) {
        if (userId == null || userId.isBlank() || userId.length() > 10) {
            return Result.error(ResultCode.BAD_REQUEST);
        }
        UserPublicInfoVo info = userMapper.getUserPublicInfo(userId);
        return info == null ? Result.error(ResultCode.USER_NOT_FOUND) : Result.success(info);
    }

    @Override
    public Result<LoginVo> login(LoginDto loginDto) {
        User user = userMapper.login(loginDto);
        if(user == null|| !bcryptPasswordEncoder.matches(loginDto.getPassword(),user.getPassword())){
            throw new ServiceException(ResultCode.PASSWORD_ERROR);
        }
        String jti = UUID.randomUUID().toString();
        String jwt = jwtUtil.generateToken(user.getUserId(),user.getNickName(),jti);
        redisUtil.set(user.getUserId(),jti,60*60);
        LoginVo loginVo = new LoginVo(user.getNickName(),user.getUserId(),jwt);
        return Result.success(loginVo);
    }

    @Override
    public Result<Void> logout(){
        redisUtil.del(UserHolder.getUserId());
        return Result.success();
    }

    @Override
    public Result<Void> register(RegDto regDto) {
        String Email = regDto.getEmail();
        String storedCode = (String) redisUtil.get(Email);
        if (storedCode == null || !storedCode.equals(regDto.getVertifiCode())) {
            return Result.error(ResultCode.EMAIL_CODE_WRONG);
        }
        redisUtil.del(Email);
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        // ② StringBuilder：用来拼字符。循环里用 + 拼字符串会反复创建新对象，浪费
        StringBuilder sb = new StringBuilder(10);
        // ③ 随机数生成器
        Random random = new Random();
        // ④ 循环 10 次，每次从字符池随机挑一个字符
        for (int i = 0; i < 10; i++) {
            // nextInt(62) 生成 0~61 的随机整数，正好当字符串下标
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        // ⑤ 转成字符串，就是最终的用户 id
        String userId = sb.toString();
        String hashPassword = bcryptPasswordEncoder.encode(regDto.getPassword());
        User user = new User();
        user.setEmail(Email);
        user.setNickName(regDto.getNickName());
        user.setPassword(hashPassword);
        user.setUserId(userId);
        try {
            userMapper.insertUser(user);
        } catch (DuplicateKeyException e) {
            if (e.getMessage().contains("idx_key_email")) {
                return Result.error(ResultCode.EMAIL_USED);
            }
            throw e;
        }
        return Result.success();
    }

    @Override
    public Result<Void> SendRegisterMail(RegDto regDto) {
        String email = regDto.getEmail();
        if (email == null || email.isBlank() || email.length() > 100 || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            return Result.error(ResultCode.BAD_REQUEST);
        }
        if(redisUtil.get(email)!=null) throw new ServiceException(ResultCode.EMAIL_CODE_SENT);
        SecureRandom random = new SecureRandom();
        int code = 100000 + random.nextInt(900000); // 100000-999999
        String verificationCode = String.valueOf(code);
        // 发送验证码给RabbitMQ
        Map<String, String> payload = new HashMap<>();
        payload.put("email", email);
        payload.put("code", verificationCode);
        // 调用工具类发送
        mqProducer.send(EXCHANGE, ROUTING_KEY, payload);
        redisUtil.set(email, verificationCode, 3*60);
        return Result.success();
    }
}

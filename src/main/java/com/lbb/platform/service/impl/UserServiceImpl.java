package com.lbb.platform.service.impl;

import com.lbb.platform.entity.User;
import com.lbb.platform.mapper.UserMapper;
import com.lbb.platform.service.UserService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import org.springframework.stereotype.Service;

/**
 * 用户Service实现类
 * 实现用户相关的业务逻辑
 */
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

} 
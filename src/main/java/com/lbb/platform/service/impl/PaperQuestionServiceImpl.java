package com.lbb.platform.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lbb.platform.entity.PaperQuestion;
import com.lbb.platform.mapper.PaperQuestionMapper;
import com.lbb.platform.service.PaperQuestionService;
import com.lbb.platform.service.PaperService;
import org.springframework.stereotype.Service;

@Service
public class PaperQuestionServiceImpl extends ServiceImpl<PaperQuestionMapper, PaperQuestion> implements PaperQuestionService {

}

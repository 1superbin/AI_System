package com.lbb.platform.service;


import com.lbb.platform.vo.AiGenerateRequestVo;
import com.lbb.platform.vo.QuestionImportVo;

import java.util.List;

/**
 * AI服务接口
 */
public interface AIService {

    List<QuestionImportVo> generateQuestions(AiGenerateRequestVo request);
}

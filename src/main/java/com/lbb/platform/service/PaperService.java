package com.lbb.platform.service;

import com.lbb.platform.entity.Paper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.lbb.platform.vo.AiPaperVo;
import com.lbb.platform.vo.PaperVo;

/**
 * 试卷服务接口
 */
public interface PaperService extends IService<Paper> {

    Paper customPaperDetailById(Integer id);

    Paper customCreatePaper(PaperVo paperVo);

    Paper customAiCreatePaper(AiPaperVo aiPaperVo);

    Paper customUpdatePaper(Integer id, PaperVo paperVo);

    void customUpdatePaperStatus(Integer id, String status);

    void customRemoveId(Integer id);

    Paper getPaperWithQuestions(Integer paperId);
} 
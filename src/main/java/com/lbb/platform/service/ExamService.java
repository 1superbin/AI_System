package com.lbb.platform.service;

import com.lbb.platform.entity.ExamRecord;
import com.baomidou.mybatisplus.extension.service.IService;
import com.lbb.platform.vo.StartExamVo;
import com.lbb.platform.vo.SubmitAnswerVo;

import java.util.List;

/**
 * 考试服务接口
 */
public interface ExamService extends IService<ExamRecord> {

    /**
     * 开始一场考试
     * @param paperId 试卷ID
     * @param studentName 考生姓名
     * @param userId  用户ID
     * @return 考试记录
     */
    ExamRecord startExam(Integer paperId, String studentName, Integer userId);

    ExamRecord customGetExamRecordById(Integer id);

    void customSubmitAnswer(Integer examRecordId, List<SubmitAnswerVo> answers);

    ExamRecord gradeExam(Integer examRecordId);
} 
 
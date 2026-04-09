package com.lbb.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.ObjectUtils;
import com.lbb.platform.entity.AnswerRecord;
import com.lbb.platform.entity.ExamRecord;
import com.lbb.platform.entity.Paper;
import com.lbb.platform.entity.Question;
import com.lbb.platform.mapper.AnswerRecordMapper;
import com.lbb.platform.mapper.ExamRecordMapper;
import com.lbb.platform.service.ExamService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lbb.platform.service.PaperService;
import com.lbb.platform.vo.StartExamVo;
import com.lbb.platform.vo.SubmitAnswerVo;
import lombok.extern.slf4j.Slf4j;
import org.checkerframework.checker.units.qual.A;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


/**
 * 考试服务实现类
 */
@Service
@Slf4j
public class ExamServiceImpl extends ServiceImpl<ExamRecordMapper, ExamRecord> implements ExamService {

    @Autowired
    private PaperService paperService;

    @Autowired
    private AnswerRecordMapper answerRecordMapper;


    //查记录
    @Override
    public ExamRecord customGetExamRecordById(Integer id) {
        //宏观：获取考试记录，考试记录对应的试卷对象，获取考试记录对应的答题记录集合
        //注意： 答题记录和顺序和考试记录的顺序相同！
        //1. 获取考试记录详情
        ExamRecord examRecord = getById(id);
        if (examRecord == null) {
            throw new RuntimeException("开始考试的记录已经被删除！");
        }
        //2. 获取考试记录对应试卷对象详情 【试卷 题目 选项 和 答案】
        Paper paper = paperService.customPaperDetailById(examRecord.getExamId());
        if (paper == null) {
            throw new RuntimeException("当前考试记录的试卷被删除！获取考试记录详情失败！");
        }
        //3. 获取考试记录对应的答题记录集合
        // 3. 加载答题记录
        List<AnswerRecord> answerRecords = answerRecordMapper.selectList(
                new QueryWrapper<AnswerRecord>().eq("exam_record_id", id));
        // 新增：按试卷题目顺序排序答题记录，保证前端展示顺序和考试时一致
        if (paper != null && paper.getQuestions() != null && !answerRecords.isEmpty()) {
            List<Long> questionOrder = paper.getQuestions().stream().map(Question::getId).toList();
            answerRecords.sort((a, b) -> {
                int idxA = questionOrder.indexOf(a.getQuestionId().longValue());
                int idxB = questionOrder.indexOf(b.getQuestionId().longValue());
                return Integer.compare(idxA, idxB);
            });
        }
        examRecord.setAnswerRecords(answerRecords);

        return examRecord;
    }

    //提交
    @Override
    public void customSubmitAnswer(Integer examRecordId, List<SubmitAnswerVo> answers) {
        // 1. 查找考试记录
        ExamRecord examRecord = this.getById(examRecordId);
        if (examRecord == null || !"进行中".equals(examRecord.getStatus())) {
            throw new RuntimeException("考试记录不存在或已完成");
        }

        // 2. 保存每一条答案
        answers.forEach(answerDto -> {
            AnswerRecord answerRecord = new AnswerRecord(examRecordId, answerDto.getQuestionId(), answerDto.getUserAnswer());
            answerRecordMapper.insert(answerRecord);
        });

        // 3. 更新考试记录状态为"已完成"
        examRecord.setEndTime(LocalDateTime.now());
        examRecord.setStatus("已完成"); // 已完成
        this.updateById(examRecord);

        // 4. 自动调用AI判卷
        log.info("试卷提交完成，开始自动AI智能判卷，考试记录ID: {}", examRecordId);
        try {
            this.gradeExam(examRecordId);
            log.info("自动AI判卷完成，考试记录ID: {}", examRecordId);
        } catch (Exception e) {
            log.error("自动AI判卷失败，考试记录ID: {}, 错误: {}", examRecordId, e.getMessage());
            // 判卷失败不影响提交，但记录错误
        }
    }

    //开考
    @Override
    public ExamRecord startExam(Integer paperId, String studentName, Integer userId) {
        // 1. 检查是否已存在未完成的考试记录
        QueryWrapper<ExamRecord> wrapper = new QueryWrapper<>();
        wrapper.eq("exam_id", paperId)
                .eq("student_name", studentName)
                .eq("status", "进行中"); // 状态: 进行中
        ExamRecord existingRecord = this.getOne(wrapper);
        if (existingRecord != null) {
            return existingRecord; // 如果有，直接返回
        }

        // 2. 创建新的考试记录
        ExamRecord examRecord = new ExamRecord();
        examRecord.setExamId(paperId); // 设置试卷ID
        examRecord.setStudentName(studentName); // 设置考生姓名
        examRecord.setStartTime(LocalDateTime.now());
        examRecord.setStatus("进行中"); // 进行中
        examRecord.setScore(0); // 初始分数为0
        examRecord.setWindowSwitches(0); // 初始窗口切换次数为0
        this.save(examRecord);
        return examRecord;
    }

    /**
     * 批阅试卷（使用AI智能判卷）
     */
    @Override
    @Transactional
    public ExamRecord gradeExam(Integer examRecordId) {
        log.info("开始AI智能判卷，考试记录ID: {}", examRecordId);

        // 1. 获取考试记录和所有答案记录
        ExamRecord examRecord = this.getById(examRecordId);
        if (examRecord == null) {
            throw new RuntimeException("考试记录不存在");
        }

        if (!"已完成".equals(examRecord.getStatus())) {
            throw new RuntimeException("考试尚未完成，无法批阅");
        }

        List<AnswerRecord> answerRecords = answerRecordMapper.selectList(
                new QueryWrapper<AnswerRecord>().eq("exam_record_id", examRecordId));

        if (answerRecords.isEmpty()) {
            log.warn("考试记录ID: {} 没有找到答案记录", examRecordId);
            examRecord.setScore(0);
            examRecord.setStatus("已批阅");
            this.updateById(examRecord);
            return examRecord;
        }

        // 2. 获取试卷中的所有题目及其分值
        Paper paper = paperService.getPaperWithQuestions(examRecord.getExamId());
        if (paper == null || paper.getQuestions() == null) {
            throw new RuntimeException("试卷信息不完整");
        }

        Map<Long, Question> questionMap = new java.util.HashMap<>();
        paper.getQuestions().forEach(q -> questionMap.put(q.getId(), q));
        //Map<Long, Question> questionMapNew = paper.getQuestions().stream().collect(Collectors.toMap(Question::getId, q -> q));

        Integer totalScore = 0;
        Integer correctCount = 0;

        log.info("开始逐题判卷，共{}道题", answerRecords.size());

        // 3. 使用AI判卷（简答题）或直接判卷（客观题）
        for (AnswerRecord record : answerRecords) {
            Question question = questionMap.get(record.getQuestionId().longValue());
            if (question == null) {
                log.warn("题目ID: {} 在试卷中不存在，跳过", record.getQuestionId());
                continue;
            }

            // 获取题目满分
            Integer maxScore = question.getPaperScore() != null ?
                    question.getPaperScore().intValue() : 10;

            try {
                if ("CHOICE".equals(question.getType()) || "JUDGE".equals(question.getType())) {
                    // 客观题：直接对比标准答案
                    String userAnswer = record.getUserAnswer() != null ? record.getUserAnswer().trim() : "";
                    String standardAnswer = question.getAnswer() != null ? question.getAnswer().getAnswer().trim() : "";

                    // 对于判断题，需要处理T/F与TRUE/FALSE的映射
                    if ("JUDGE".equals(question.getType())) {
                        // 统一转换为TRUE/FALSE格式进行比较
                        userAnswer = normalizeJudgeAnswer(userAnswer);
                        standardAnswer = normalizeJudgeAnswer(standardAnswer);
                    }

                    if (userAnswer.equals(standardAnswer)) {
                        // 答案完全正确
                        record.setScore(maxScore);
                        record.setIsCorrect(1); // 完全正确
                        // 选择题和判断题不设置AI评语
                        record.setAiCorrection(null);
                        correctCount++;
                    } else {
                        // 答案错误
                        record.setScore(0);
                        record.setIsCorrect(0); // 错误
                        // 选择题和判断题不设置AI评语
                        record.setAiCorrection(null);
                    }

                    log.info("客观题判卷完成，题目ID: {}, 用户答案: {}, 标准答案: {}, 得分: {}/{}",
                            question.getId(), record.getUserAnswer(), question.getAnswer().getAnswer(), record.getScore(), maxScore);

                } else if ("TEXT".equals(question.getType())) {

                }

                totalScore += record.getScore();

            } catch (Exception e) {
                log.error("判卷失败，题目ID: {}, 错误: {}", question.getId(), e.getMessage());
                // 判卷失败时给0分
                record.setScore(0);
                record.setIsCorrect(0);
                record.setAiCorrection("系统判卷失败，请联系管理员");
            }

            // 更新答案记录
            answerRecordMapper.updateById(record);
        }

        // 4. 生成考试总评，使用实际答题数量
        String examSummary = ""; //

        examRecord.setScore(totalScore);
        examRecord.setStatus("已批阅");
        examRecord.setAnswers(examSummary); // 将AI总评存储在answers字段中
        this.updateById(examRecord);

        log.info("AI智能判卷完成，考试记录ID: {}, 总分: {}/{}",
                examRecordId, totalScore, paper.getTotalScore());

        return examRecord;

    }

    /**
     * 标准化判断题答案，将T/F转换为TRUE/FALSE
     *
     * @param answer 原始答案
     * @return 标准化后的答案
     */
    private String normalizeJudgeAnswer(String answer) {
        if (answer == null || answer.trim().isEmpty()) {
            return "";
        }

        String normalized = answer.trim().toUpperCase();
        switch (normalized) {
            case "T":
            case "TRUE":
            case "正确":
                return "TRUE";
            case "F":
            case "FALSE":
            case "错误":
                return "FALSE";
            default:
                return normalized;
        }
    }

}


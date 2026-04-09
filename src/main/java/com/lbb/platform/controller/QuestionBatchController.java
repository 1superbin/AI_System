package com.lbb.platform.controller;

import com.lbb.platform.common.Result;
import com.lbb.platform.service.AIService;
import com.lbb.platform.service.QuestionService;
import com.lbb.platform.utils.ExcelUtil;
import com.lbb.platform.vo.AiGenerateRequestVo;
import com.lbb.platform.vo.QuestionImportVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/questions/batch")
@CrossOrigin(origins = "*")
@Tag(name = "题目批量操作", description = "题目批量管理相关操作")
public class QuestionBatchController {

    @Autowired
    private QuestionService questionService;

    @Autowired
    private AIService aiService;

    @GetMapping("/template")
    @Operation(summary = "下载Excel导入模板")
    public ResponseEntity<byte[]> downloadTemplate() throws IOException {
        byte[] template = ExcelUtil.generateTemplate();
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment;filename=question_import_template.xlsx")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(template);
    }

    @PostMapping("/preview-excel")
    @Operation(summary = "预览Excel文件内容")
    public Result<List<QuestionImportVo>> previewExcel(
            @Parameter(description = "Excel文件") @RequestParam("file") MultipartFile file) throws IOException {
        List<QuestionImportVo> questionImportVoList = questionService.preViewExcel(file);
        log.info("预览Excel解析成功，题目数量={}", questionImportVoList.size());
        return Result.success(questionImportVoList);
    }

    @PostMapping("/import-excel")
    @Operation(summary = "从Excel文件批量导入题目")
    public Result<String> importFromExcel(
            @Parameter(description = "Excel文件") @RequestParam("file") MultipartFile file) {
        return Result.error("暂未实现");
    }

    @PostMapping("/ai-generate")
    @Operation(summary = "AI智能生成题目")
    public Result<List<QuestionImportVo>> generateQuestionsByAi(
            @RequestBody @Validated AiGenerateRequestVo request) {
        List<QuestionImportVo> questions = aiService.generateQuestions(request);
        if (questions == null || questions.isEmpty()) {
            throw new RuntimeException("AI没有生成任何题目");
        }

        for (int i = 0; i < questions.size(); i++) {
            String error = validateSingleQuestion(questions.get(i), i + 1);
            if (error != null) {
                throw new RuntimeException("AI生成结果校验失败：" + error);
            }
        }

        log.info("AI生成题目成功，topic={}, expectedCount={}, actualCount={}",
                request.getTopic(), request.getCount(), questions.size());

        return Result.success(questions, "AI生成题目成功");
    }

    @PostMapping("/import-questions")
    @Operation(summary = "批量导入题目")
    public Result<String> importQuestions(@RequestBody List<QuestionImportVo> questions) {
        int successCount = questionService.importBatchQuestions(questions);
        log.info("批量导入题目成功，总数={}, 成功数={}", questions.size(), successCount);
        return Result.success("批量导入完成，总数：%s，成功导入：%s".formatted(questions.size(), successCount));
    }

    @PostMapping("/validate")
    @Operation(summary = "验证题目数据")
    public Result<String> validateQuestions(@RequestBody List<QuestionImportVo> questions) {
        for (int i = 0; i < questions.size(); i++) {
            String error = validateSingleQuestion(questions.get(i), i + 1);
            if (error != null) {
                return Result.error(error);
            }
        }
        return Result.success("题目校验通过");
    }

    private String validateSingleQuestion(QuestionImportVo question, int index) {
        if (question.getTitle() == null || question.getTitle().trim().isEmpty()) {
            return String.format("第%d题：题目内容不能为空", index);
        }

        if (question.getType() == null || question.getType().trim().isEmpty()) {
            return String.format("第%d题：题目类型不能为空", index);
        }

        if (!"CHOICE".equals(question.getType()) && !"JUDGE".equals(question.getType()) && !"TEXT".equals(question.getType())) {
            return String.format("第%d题：题目类型必须是 CHOICE、JUDGE 或 TEXT", index);
        }

        if ("CHOICE".equals(question.getType())) {
            if (question.getChoices() == null || question.getChoices().isEmpty()) {
                return String.format("第%d题：选择题必须有选项", index);
            }

            if (question.getChoices().size() < 2) {
                return String.format("第%d题：选择题至少需要 2 个选项", index);
            }

            boolean hasCorrectAnswer = question.getChoices().stream()
                    .anyMatch(choice -> choice.getIsCorrect() != null && choice.getIsCorrect());

            if (!hasCorrectAnswer) {
                return String.format("第%d题：选择题必须有正确答案", index);
            }
        } else if (question.getAnswer() == null || question.getAnswer().trim().isEmpty()) {
            return String.format("第%d题：%s必须有答案", index,
                    "JUDGE".equals(question.getType()) ? "判断题" : "简答题");
        }

        return null;
    }
}

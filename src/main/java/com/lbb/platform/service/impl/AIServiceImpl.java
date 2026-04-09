package com.lbb.platform.service.impl;

import com.lbb.platform.service.AIService;
import com.lbb.platform.vo.AiGenerateRequestVo;
import com.lbb.platform.vo.AiQuestionGenerateResponseVo;
import com.lbb.platform.vo.QuestionImportVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.Duration;
import org.springframework.retry.support.RetryTemplate;

import java.util.*;
import java.util.stream.Collectors;

/**
 * AI服务实现类（Spring AI 推荐写法）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AIServiceImpl implements AIService {

    // ✅ Spring AI 提供的统一 AI 客户端（类似 RestTemplate / WebClient）
// 👉 用来和大模型（Qwen / GPT）交互
// 👉 已经帮你封装：请求、响应、JSON解析等
    private final ChatClient chatClient;

    private static final String DEFAULT_TYPES = "CHOICE,JUDGE,TEXT";
    private static final String DEFAULT_DIFFICULTY = "MEDIUM";
    private static final Integer DEFAULT_SCORE = 5;

    @Override
    public List<QuestionImportVo> generateQuestions(AiGenerateRequestVo request) {


        // 2. 配置 Qwen/OpenAI 参数
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model("qwen3.5-flash")
                .temperature(0.2)
                .maxTokens(resolveMaxTokens(request.getCount()))
                .build();

        try {
            // 3. 链式调用
            AiQuestionGenerateResponseVo response = chatClient.prompt()
                    // 系统提示词：注入自动生成的格式说明 {format}
                    .system( buildSystemPrompt())
                    // 用户提示词：描述具体任务
                    .user(u -> u.text(buildUserPrompt(request)))
                    .options(options)
                    .call()
                    .entity(AiQuestionGenerateResponseVo.class); //  自动剥离Markdown并解析为对象

            if (response == null || response.getQuestions() == null) {
                return Collections.emptyList();
            }

            // 4. 数据标准化与清洗
            return response.getQuestions().stream()
                    .filter(Objects::nonNull)
                    .map(q -> normalizeQuestion(q, request))
                    .toList();

        } catch (Exception e) {
            log.error("AI题目生成异常, 主题: {}, 原因: {}", request.getTopic(), e.getMessage(), e);
            throw new RuntimeException("生成题目失败，请稍后重试");
        }
    }

    /**
     * 按题目数量动态限制最大输出长度。
     * 题目越多，需要更大的 token 上限，但也要避免无限生成导致响应过慢。
     */
    private Integer resolveMaxTokens(Integer count) {
        int safeCount = (count == null || count < 1) ? 1 : Math.min(count, 20);

        // 每题平均 token
        int tokensPerQuestion = 1500;

        // 预估总 token
        int estimated = safeCount * tokensPerQuestion;

        // 加 buffer（防止不够）
        int withBuffer = (int) (estimated * 1.4);

        // 设置上限（防止过大）
        int maxLimit = 30000;

        return Math.min(withBuffer, maxLimit);
    }

    private String buildSystemPrompt() {
        return """
                你是一个在线学习平台的题库生成助手。
                你必须严格按照要求生成考试题目，并且只返回 JSON。

                规则如下：
                1. 题目类型只允许 CHOICE、JUDGE、TEXT。
                2. CHOICE 题必须包含 choices，至少 2 个选项，并使用 isCorrect 标记正确答案。
                3. JUDGE 题 answer 必须为 TRUE 或 FALSE。
                4. TEXT 题必须包含 answer，keywords 提供 3 到 6 个关键词（英文逗号分隔）。
                5. difficulty 只允许 EASY、MEDIUM、HARD。
                6. multi 仅用于 CHOICE 题。
                7. 不要输出 Markdown、解释说明或额外文本。
                """;
    }

    // ❗ 已删除 format 参数
    private String buildUserPrompt(AiGenerateRequestVo request) {
        return """
                请围绕以下要求批量生成题目：

                主题：%s
                数量：%s
                题型：%s
                难度：%s
                分类ID：%s
                是否允许多选题：%s
                附加要求：%s

                返回结果要求：
                             1. 返回一个 JSON 对象
                             2. JSON 对象包含字段 questions
                             3. questions 是数组
                             4. questions 中每个元素包含以下字段：
                                title
                                type
                                choices
                                answer
                                analysis
                                difficulty
                                categoryId
                                score
                                multi
                                keywords
                             5. 如果 type=CHOICE，必须提供 choices，且至少 2 个选项
                             6. 如果 type=JUDGE，answer 只能是 TRUE 或 FALSE
                             7. 如果 type=TEXT，必须提供 answer 和 keywords
                             8. 不要返回任何说明文字，只返回 JSON
                """.formatted(
                request.getTopic(),
                request.getCount(),
                normalizeTypes(request.getTypes()),
                normalizeDifficulty(request.getDifficulty()),
                request.getCategoryId(),
                Boolean.TRUE.equals(request.getIncludeMultiple()),
                defaultText(request.getRequirements(), "无")
        );
    }

    private QuestionImportVo normalizeQuestion(QuestionImportVo question, AiGenerateRequestVo request) {
        // 统一题目类型（防止 AI 返回 choice / 单选 / 空值)
        question.setType(normalizeType(question.getType()));
        question.setDifficulty(normalizeDifficulty(defaultText(question.getDifficulty(), request.getDifficulty())));
        question.setCategoryId(question.getCategoryId() != null ? question.getCategoryId() : request.getCategoryId());
        question.setScore(question.getScore() != null ? question.getScore() : DEFAULT_SCORE);
        question.setTitle(defaultText(question.getTitle(), "").trim());
        question.setAnalysis(defaultText(question.getAnalysis(), "").trim());

        if ("CHOICE".equals(question.getType())) {
            List<QuestionImportVo.ChoiceImportDto> choices = question.getChoices();
            if (choices == null || choices.isEmpty()) {
                throw new RuntimeException("AI生成的选择题缺少选项：" + question.getTitle());
            }

            List<QuestionImportVo.ChoiceImportDto> normalizedChoices = new ArrayList<>();
            int correctCount = 0;
            for (int i = 0; i < choices.size(); i++) {
                QuestionImportVo.ChoiceImportDto choice = choices.get(i);
                if (choice == null || choice.getContent() == null || choice.getContent().trim().isEmpty()) {
                    continue;
                }
                choice.setContent(choice.getContent().trim());
                choice.setSort(i);
                choice.setIsCorrect(Boolean.TRUE.equals(choice.getIsCorrect()));
                if (choice.getIsCorrect()) {
                    correctCount++;
                }
                normalizedChoices.add(choice);
            }

            if (normalizedChoices.size() < 2 || correctCount == 0) {
                throw new RuntimeException("AI生成的选择题格式不合法：" + question.getTitle());
            }

            question.setChoices(normalizedChoices);
            question.setMulti(correctCount > 1);
            question.setAnswer(null);
            question.setKeywords(null);
            return question;
        }

        question.setChoices(null);
        question.setMulti(false);
        question.setAnswer(defaultText(question.getAnswer(), "").trim());

        if ("JUDGE".equals(question.getType())) {
            question.setAnswer(question.getAnswer().toUpperCase());
            if (!Arrays.asList("TRUE", "FALSE").contains(question.getAnswer())) {
                throw new RuntimeException("AI生成的判断题答案非法：" + question.getTitle());
            }
            question.setKeywords(null);
            return question;
        }

        question.setKeywords(defaultText(question.getKeywords(), "").trim());
        return question;
    }

    private String normalizeTypes(String types) {
        if (types == null || types.trim().isEmpty()) {
            return DEFAULT_TYPES;
        }
        return Arrays.stream(types.split(","))
                .map(this::normalizeType)
                .distinct()
                .collect(Collectors.joining(","));
    }

    private String normalizeType(String type) {
        String normalized = defaultText(type, "TEXT").trim().toUpperCase();
        if (!Arrays.asList("CHOICE", "JUDGE", "TEXT").contains(normalized)) {
            return "TEXT";
        }
        return normalized;
    }

    private String normalizeDifficulty(String difficulty) {
        String normalized = defaultText(difficulty, DEFAULT_DIFFICULTY).trim().toUpperCase();
        if (!Arrays.asList("EASY", "MEDIUM", "HARD").contains(normalized)) {
            return DEFAULT_DIFFICULTY;
        }
        return normalized;
    }

    private String defaultText(String value, String defaultValue) {
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        return value;
    }
}
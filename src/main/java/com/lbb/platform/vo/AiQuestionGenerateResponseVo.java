package com.lbb.platform.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "AI题目生成结果")
public class AiQuestionGenerateResponseVo {

    @Schema(description = "生成的题目列表")
    private List<QuestionImportVo> questions;
}

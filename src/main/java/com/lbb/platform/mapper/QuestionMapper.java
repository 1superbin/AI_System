package com.lbb.platform.mapper;


import com.lbb.platform.entity.Question ;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 题目Mapper接口
 * 继承MyBatis Plus的BaseMapper，提供基础的CRUD操作
 */
public interface QuestionMapper extends BaseMapper<Question> {
    //每个分类数量
    @Select("SELECT category_id, COUNT(*) as count FROM questions where is_deleted = 0 GROUP BY category_id ;")
    List<Map<Long,Long>> getCategoryQuestionCount();

    /**
     * 根据试卷id查询题目集合
     * @param paperId
     * @return
     */
    List<Question> customQueryQuestionListByPaperId(Long paperId);


} 
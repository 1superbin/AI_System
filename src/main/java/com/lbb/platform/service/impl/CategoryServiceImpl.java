package com.lbb.platform.service.impl;


import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lbb.platform.entity.Category;
import com.lbb.platform.entity.Question;
import com.lbb.platform.mapper.CategoryMapper;
import com.lbb.platform.mapper.QuestionMapper;
import com.lbb.platform.service.CategoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


@Slf4j
@Service
public class CategoryServiceImpl extends ServiceImpl<CategoryMapper, Category> implements CategoryService {


    @Autowired
    private QuestionMapper questionMapper;

    //查询分类和数量
    @Override
    public List<Category> findCategoryList() {
        //1、查询所有分类信息
        LambdaQueryWrapper<Category> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.orderByAsc(Category::getSort);
        List<Category> categoryList = list(queryWrapper);

        //2、查询分类数量
        List<Map<Long, Long>> categoryQuestionCount = questionMapper.getCategoryQuestionCount();

        //3、数量赋值给分类集合
        Map<Long, Long> countMap = categoryQuestionCount.stream().collect(Collectors.toMap(m -> m.get("category_id"), m -> m.get("count")));
        for (Category category : categoryList) {
            Long id = category.getId();
            category.setCount(countMap.getOrDefault(id,0L));
        }

        //4、返回查询集合
        return categoryList;
    }

    //查询分类 树状
    @Override
    public List<Category> getCategoryTree() {
        //1、查询所有分类信息
        LambdaQueryWrapper<Category> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.orderByAsc(Category::getSort);
        List<Category> categoryList = list(queryWrapper);

        //2、查询分类数量
        List<Map<Long, Long>> categoryQuestionCount = questionMapper.getCategoryQuestionCount();

        //3、数量赋值给分类集合
        Map<Long, Long> countMap = categoryQuestionCount.stream().collect(Collectors.toMap(m -> m.get("category_id"), m -> m.get("count")));
        for (Category category : categoryList) {
            Long id = category.getId();
            category.setCount(countMap.getOrDefault(id,0L));
        }

        //4.分类信息分组（parent_id)
        Map<Long, List<Category>> longListMap = categoryList.stream().collect(Collectors.groupingBy(Category::getParentId));

        //5.筛选分类信息级别
        List<Category> parentCategoryList = categoryList.stream().filter(c -> c.getParentId() == 0).collect(Collectors.toList());

        //6.循环获得子分类，并计算总数
        for(Category category : parentCategoryList){
            List<Category> songCategoryList = longListMap.getOrDefault(category.getId(), new ArrayList<>());
            category.setChildren(songCategoryList);

            Long sonCount = songCategoryList.stream().collect(Collectors.summingLong(Category::getCount));
            category.setCount(category.getCount() + sonCount);
        }

        return parentCategoryList;
    }

    //添加分类
    @Override
    public void addCategory(Category category) {
        LambdaQueryWrapper<Category> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(Category::getParentId, category.getParentId());
        lambdaQueryWrapper.eq(Category::getName, category.getName());
        long count = count(lambdaQueryWrapper);

        if (count > 0) {
            Category parent = getById(category.getParentId());
            throw new RuntimeException("在%s父分类下，已存在：%s的子分类，本次添加失败".formatted(parent.getName(),category.getName()));
        }
        save(category);
    }

    //更新分类
    @Override
    public void updateCategory(Category category) {
        LambdaQueryWrapper<Category> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(Category::getParentId, category.getParentId());
        lambdaQueryWrapper.eq(Category::getName, category.getName());
        lambdaQueryWrapper.ne(Category::getId, category.getId());
        long count = count(lambdaQueryWrapper);

        if (count > 0) {
            Category parent = getById(category.getParentId());
            throw new RuntimeException("在%s父分类下，已存在：%s的子分类，本次更新失败".formatted(parent.getName(),category.getName()));
        }

        updateById(category);
    }

    //删除分类
    @Override
    public void deleteCategory(Long id) {
        //是否是一级
        Category category = getById(id);
        if(category.getParentId() == 0){
            throw new RuntimeException("不能删除一级标题！");
        }
        //是否有关联题目
        LambdaQueryWrapper<Question> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(Question::getCategoryId, id);
        Long l = questionMapper.selectCount(lambdaQueryWrapper);
        if (l > 0){
            throw new RuntimeException("当前的:%s分类，关联了%s道题目,无法删除！".formatted(category.getName(),l));
        }
        //删除
        removeById(id);
    }
}
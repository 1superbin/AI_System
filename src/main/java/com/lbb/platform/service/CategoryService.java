package com.lbb.platform.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.lbb.platform.entity.Category;

import java.util.List;

public interface CategoryService extends IService<Category> {
    //查询分类，分类数量
    List<Category> findCategoryList();

    //查询分类 树状
    List<Category> getCategoryTree();

    //添加分类
    void addCategory(Category category);

    //更新分类
    void updateCategory(Category category);

    //删除分类
    void deleteCategory(Long id);
}
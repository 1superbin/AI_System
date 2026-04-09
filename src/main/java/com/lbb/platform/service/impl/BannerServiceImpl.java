package com.lbb.platform.service.impl;

import com.baomidou.mybatisplus.core.toolkit.ObjectUtils;
import com.lbb.platform.entity.Banner;
import com.lbb.platform.mapper.BannerMapper;
import com.lbb.platform.service.BannerService;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lbb.platform.service.FileUploadService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 轮播图服务实现类
 */
@Service
public class BannerServiceImpl extends ServiceImpl<BannerMapper, Banner> implements BannerService {

    @Autowired
    private FileUploadService fileUploadService;
    @Override
    public String uploadImage(MultipartFile file) throws Exception {
        //1、非空
        if (file.isEmpty()) {
            throw new RuntimeException("请选择文件!");
        }
        //2、格式校验
        String contentType = file.getContentType();
        if(!contentType.startsWith("image") || ObjectUtils.isEmpty(contentType)){
            throw new RuntimeException("只能上传图片!");
        }
        //3、大小限制
        if(file.getSize() > 5 * 1024 * 1024){
            throw new RuntimeException("文件太大，超过5MB!");
        }
        //4、上传
        String url = fileUploadService.uploadfile("banner", file);
        //5、结果
        return url;
    }
}
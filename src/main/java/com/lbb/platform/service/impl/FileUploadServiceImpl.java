package com.lbb.platform.service.impl;

import com.lbb.platform.config.properties.MinioProperties;
import com.lbb.platform.service.FileUploadService;
import io.minio.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;


@Service
@Slf4j
public class FileUploadServiceImpl implements FileUploadService {

    @Autowired
    private MinioClient minioClient;
    @Autowired
    private MinioProperties  minioProperties;
    @Override
    public String uploadfile(String folder,MultipartFile file) throws Exception{
        //1、判断是否有桶
        boolean bucketExists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(minioProperties.getBucketName()).build());
        //2、不存在，创建桶,设置权限
        if (!bucketExists) {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(minioProperties.getBucketName()).build());
            String config = """
                        {
                              "Statement" : [ {
                                "Action" : "s3:GetObject",
                                "Effect" : "Allow",
                                "Principal" : "*",
                                "Resource" : "arn:aws:s3:::%s/*"
                              } ],
                              "Version" : "2012-10-17"
                        }
                    """.formatted(minioProperties.getBucketName());
            minioClient.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(minioProperties.getBucketName()).config(config).build());

        }
        //3、上传对象
        //改个不重复的名字
        String fileName = folder + "/" + new SimpleDateFormat("yyyyMMddHHmmss").format(new Date()) + "/" + UUID.randomUUID().toString().replaceAll("-","")+"_"+ file.getOriginalFilename();
        log.info("处理后的名字为：{}",fileName);

        minioClient.putObject(PutObjectArgs.builder()
                        .bucket(minioProperties.getBucketName())
                        .contentType(file.getContentType())
                        .object(fileName)
                        .stream(file.getInputStream(), file.getSize(), -1)
                        .build());

        //4、回显地址
        String url = String.join("/", minioProperties.getEndpoint(), minioProperties.getBucketName(), fileName);
        log.info("{}上传到minio，地址为：{}",fileName,url);
        return url;
    }
}

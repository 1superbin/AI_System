package com.lbb.platform.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(value = Exception.class)
    public Result<String> handleException(Exception e){
        e.printStackTrace();
        log.error("出现错误：{}",e.getMessage());
        return Result.error(e.getMessage());
    }
}

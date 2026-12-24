package com.neuedu.cloudhospital.modules.record.controller;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.modules.record.service.RecordFailure;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;

@RestControllerAdvice(assignableTypes=RecordController.class)
public class RecordErrors {
    private ResponseEntity<ApiResponse<Void>> error(int http,int code,String message) {
        return ResponseEntity.status(http).body(new ApiResponse<>(code,message,null,UUID.randomUUID().toString()));
    }

    @ExceptionHandler(RecordFailure.class)
    ResponseEntity<ApiResponse<Void>> business(RecordFailure e) {
        return error(e.status,e.code,e.getMessage());
    }

    @ExceptionHandler({ServletRequestBindingException.class,MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class,HttpMessageNotReadableException.class})
    ResponseEntity<ApiResponse<Void>> invalid() { return error(400,10001,"请求参数错误"); }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<ApiResponse<Void>> conflict() { return error(409,10009,"重复操作或本次就诊已有病历"); }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiResponse<Void>> denied() { return error(403,20003,"无权访问"); }

    @ExceptionHandler(org.springframework.beans.factory.NoSuchBeanDefinitionException.class)
    ResponseEntity<ApiResponse<Void>> unavailable() { return error(503,50001,"跨组依赖未接入"); }

    @ExceptionHandler(org.springframework.dao.DataAccessException.class)
    ResponseEntity<ApiResponse<Void>> storage() { return error(500,50002,"病历存储异常"); }
}

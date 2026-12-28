package com.neuedu.cloudhospital.modules.record.controller;

import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.modules.record.service.RecordFailure;
import com.neuedu.cloudhospital.modules.record.service.Workspace;
import org.springframework.web.context.request.*;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;

/** 仅处理病历控制器的异常，避免改变其他组接口的返回格式。 */
@RestControllerAdvice(assignableTypes=RecordController.class)
public class RecordErrors {
    private final org.springframework.beans.factory.ObjectProvider<Workspace> workspace;
    public RecordErrors(org.springframework.beans.factory.ObjectProvider<Workspace> workspace) {this.workspace=workspace;}

    /** 失败发生在业务事务退出后。只记路径中的编号，不读取请求体或异常原文。 */
    private void failure(int code,String trace) {
        try {
            var w=workspace.getIfAvailable();
            if(w==null) return;
            var request=((ServletRequestAttributes)RequestContextHolder.currentRequestAttributes()).getRequest();
            var variables=(java.util.Map<?,?>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
            var handler=(org.springframework.web.method.HandlerMethod) request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE);
            String action=switch(handler.getMethod().getName()) {
                case "archiveRecord" -> "病历归档";
                case "review" -> "医生复核";
                case "inspect" -> "分级质检";
                case "commit","editRecord","draftRecord" -> "保存版本";
                case "save" -> "自动暂存";
                case "discard" -> "放弃暂存";
                case "pdf" -> "导出 PDF";
                case "polish" -> "智能润色";
                default -> handler.getMethod().getName();
            };
            long visit=0;
            Long id=null;
            Integer version=null;
            if(variables.containsKey("encounterId")) visit=Long.parseLong(variables.get("encounterId").toString());
            else if(variables.containsKey("visit")) visit=Long.parseLong(variables.get("visit").toString());
            else if(variables.containsKey("id") && !request.getRequestURI().contains("/workflows/")) {
                id=Long.valueOf(variables.get("id").toString());
                var s=w.db().detail(id).summary();
                visit=s.encounterId();
                version=s.version();
            }
            w.store().log(code==20001?0L:w.access().user().userId(),visit,id,version,action,code,trace,"");
        } catch(RuntimeException unavailable) {
            org.slf4j.LoggerFactory.getLogger(RecordErrors.class).warn("病历失败事件无法写入 traceId={}",trace);
        }
    }

    /** 错误响应保留业务码和追踪编号，data 置空，避免返回数据库或模型的原始错误。 */
    private ResponseEntity<ApiResponse<Void>> error(int http,int code,String message) {
        String trace=Workspace.trace();
        failure(code,trace);
        return ResponseEntity.status(http).body(new ApiResponse<>(code,message,null,trace));
    }

    @ExceptionHandler(BizException.class)
    ResponseEntity<ApiResponse<Void>> dependency(BizException e) {
        var code=e.errorCode();
        return error(code.status().value(),code.code(),code.defaultMessage());
    }

    @ExceptionHandler(RecordFailure.class)
    ResponseEntity<ApiResponse<Void>> business(RecordFailure e) {
        return error(e.status,e.code,e.getMessage());
    }

    @ExceptionHandler({ServletRequestBindingException.class,MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class,HttpMessageNotReadableException.class})
    ResponseEntity<ApiResponse<Void>> invalid() { return error(400,10001,"请求参数错误"); }

    /** 并发请求即使同时通过前置检查，数据库唯一约束仍会拦住重复写入。 */
    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<ApiResponse<Void>> conflict() { return error(409,10009,"重复操作或本次就诊已有病历"); }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiResponse<Void>> denied() { return error(403,20003,"无权访问"); }

    /** 依赖接口未注册时明确告知服务不可用，避免被误解为没有诊断或处方。 */
    @ExceptionHandler(org.springframework.beans.factory.NoSuchBeanDefinitionException.class)
    ResponseEntity<ApiResponse<Void>> unavailable() { return error(503,50001,"跨组依赖未接入"); }

    @ExceptionHandler(org.springframework.dao.DataAccessException.class)
    ResponseEntity<ApiResponse<Void>> storage() { return error(500,50002,"病历存储异常"); }
}

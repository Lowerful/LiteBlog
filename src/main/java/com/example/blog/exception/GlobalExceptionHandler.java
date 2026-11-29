package com.example.blog.exception;

import com.example.blog.common.Result;
import com.example.blog.common.ResultCode;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理器：全项目唯一一个把异常翻译成响应的地方。
 *
 * 工作原理：@RestControllerAdvice + @ExceptionHandler 组成的拦截网，
 * 任何 Controller 抛出的异常都会先到这里，匹配到对应类型就走对应方法，
 * 匹配不到就走最后的 Exception 兜底。
 *
 * 好处：Controller / Service 里再也不需要 try-catch + 手工组装错误返回，
 * 业务代码只负责"发现问题就抛异常"。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常：属于预期内的失败，用它的 code 和 message，只记 info 日志 */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        log.info("业务异常: code={}, message={}", e.getResultCode().getCode(), e.getMessage());
        return Result.fail(e.getResultCode().getCode(), e.getMessage());
    }

    /** @Valid 校验请求体（DTO）失败：取第一条错误信息返回给前端 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(err -> err.getField() + " " + err.getDefaultMessage())
                .orElse("请求参数错误");
        log.info("参数校验失败: {}", message);
        return Result.fail(ResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * 校验 Controller 方法参数（@RequestParam / @PathVariable 上直接加约束注解）失败。
     * 注意版本差异：Spring Framework 6.1 起控制器方法参数校验改为内置机制，
     * 失败抛的是 HandlerMethodValidationException，不再是 ConstraintViolationException。
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public Result<Void> handleHandlerMethodValidation(HandlerMethodValidationException e) {
        String message = e.getAllErrors().stream()
                .map(MessageSourceResolvable::getDefaultMessage)
                .findFirst()
                .orElse("请求参数错误");
        log.info("参数校验失败: {}", message);
        return Result.fail(ResultCode.BAD_REQUEST.getCode(), message);
    }

    /** 校验普通 Bean（非 Controller 方法参数，如 @Validated 的 Service）的入参失败 */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolation(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .findFirst()
                .map(v -> v.getMessage())
                .orElse("请求参数错误");
        log.info("参数校验失败: {}", message);
        return Result.fail(ResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * 请求体解析失败（JSON 语法错误、类型不匹配、缺 @RequestBody 的 body 等）。
     * 这是切片测试发现的历史遗留问题：此前没有专门处理器，该异常一路落到
     * Exception 兜底返回 500——但"客户端发的 body 是坏的"是地道的 400。
     * 500 的告警语义留给真正的服务器故障，别被低级输入污染
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleMessageNotReadable(HttpMessageNotReadableException e) {
        log.info("请求体解析失败: {}", e.getMessage());
        return Result.fail(ResultCode.BAD_REQUEST.getCode(), "请求体格式错误，请检查 JSON 语法");
    }

    /**
     * 上传文件超过 multipart 大小限制。这个异常在请求进入 Controller 之前
     * 就被容器抛出（multipart 解析阶段），不走常规业务流程，
     * 若不翻译会让用户看到兜底的 500——把可预期的失败还给可预期的状态码
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleMaxUploadSize(MaxUploadSizeExceededException e) {
        log.info("上传文件过大: {}", e.getMessage());
        return Result.fail(ResultCode.BAD_REQUEST.getCode(), "文件大小超过限制（最大 2MB）");
    }

    /**
     * 访问了不存在的路径/静态资源（Spring 6.1+ 资源链抛出的 NoResourceFoundException）。
     * 同类问题第二次出现就说明有规律了：所有"客户端导致的失败"（坏 JSON、坏参数、
     * 不存在的路径）都要有专门翻译，否则都会落进 Exception 兜底被误报成 500，
     * 污染错误告警。后端是纯 API 服务，浏览器直接访问根路径本就无页面，404 是正确答案
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public Result<Void> handleNoResourceFound(NoResourceFoundException e) {
        log.info("资源不存在: {}", e.getResourcePath());
        return Result.fail(ResultCode.NOT_FOUND.getCode(), "接口或资源不存在");
    }

    /** 兜底：任何没被预期的异常。记 error 日志（带堆栈），对外只说"服务器内部错误" */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("未处理异常", e);
        return Result.fail(ResultCode.INTERNAL_ERROR);
    }
}

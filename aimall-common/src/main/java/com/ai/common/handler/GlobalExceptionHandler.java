package com.ai.common.handler;

import com.ai.common.enums.StatusCode;
import com.ai.common.exception.ErrorException;
import com.ai.common.exception.WarmException;
import com.ai.common.results.Result;
import com.ai.common.utils.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import static com.ai.common.enums.StatusCode.*;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler{
    @ExceptionHandler
    public Result<String> handleException(Exception e){
        log.error("捕获{}异常", e.getClass().getSimpleName(), e);
        return Result.error(FAILURE);
    }

    @ExceptionHandler
    public Result<String> handleException(ErrorException e){
        StatusCode sc = e.getStatusCode();
        log.error("捕获{}异常: code={}, desc={}", e.getClass().getSimpleName(), sc.getCode(), e.getMessage());
        return Result.error(sc);
    }

    @ExceptionHandler
    public Result<String> handleException(WarmException e){
        StatusCode sc = e.getStatusCode();
        log.warn("捕获{}异常: code={}, desc={}", e.getClass().getSimpleName(), sc.getCode(), e.getMessage());
        return Result.error(sc);
    }

    @ExceptionHandler
    public Result<String> handleException(AuthorizationDeniedException e){
        log.warn("捕获AuthorizationDeniedException异常: UserId={}, Roles={}", UserContext.getUserId(), UserContext.getRoles(), e);
        return Result.error(ACCESS_DENIED);
    }

    @ExceptionHandler
    public Result<String> handleException(UsernameNotFoundException e){
        log.error("捕获UsernameNotFoundException异常, desc={}", e.getMessage());
        return Result.error(USERNAME_NOT_FOUND);
    }
}

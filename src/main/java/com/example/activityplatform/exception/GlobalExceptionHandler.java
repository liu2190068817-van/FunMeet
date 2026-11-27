package com.example.activityplatform.exception;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.exception.ActivityCapacityBelowRegistrationsException;
import com.example.activityplatform.exception.ActivityHasRegistrationsException;
import com.example.activityplatform.exception.ActivityNotEditableException;
import com.example.activityplatform.exception.ActivityOwnershipException;
import com.example.activityplatform.exception.InvalidActivityUpdateException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 统一处理通知不存在或不属于当前用户的请求。
     *
     * @return 通知不存在错误响应
     */
    @ExceptionHandler(NotificationNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> notificationNotFound() {
        return Result.error("NOTIFICATION_NOT_FOUND");
    }

    /**
     * 统一处理活动尚未满员却尝试加入候补的请求。
     */
    @ExceptionHandler(ActivityNotFullException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> activityNotFull() {
        return Result.error("ACTIVITY_NOT_FULL");
    }

    /**
     * 统一处理重复加入候补队列的请求。
     */
    @ExceptionHandler(AlreadyWaitlistedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> alreadyWaitlisted() {
        return Result.error("ALREADY_WAITLISTED");
    }

    /**
     * 统一处理退出不存在候补记录的请求。
     */
    @ExceptionHandler(WaitlistNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> waitlistNotFound() {
        return Result.error("WAITLIST_NOT_FOUND");
    }

    /**
     * 统一处理活动拒绝请求的业务校验错误。
     *
     * @return 活动拒绝请求错误响应
     */
    @ExceptionHandler(InvalidActivityRejectionRequestException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> invalidActivityRejectionRequest() {
        return Result.error("INVALID_ACTIVITY_REJECTION");
    }

    /**
     * 统一处理创建活动请求中的业务校验错误。
     *
     * @return 创建活动请求错误响应
     */
    @ExceptionHandler(InvalidActivityRequestException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> invalidActivityRequest() {
        return Result.error("INVALID_ACTIVITY_REQUEST");
    }

    /**
     * 统一处理活动修改字段和业务规则错误。
     *
     * @return 活动修改请求错误响应
     */
    @ExceptionHandler(InvalidActivityUpdateException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> invalidActivityUpdate() {
        return Result.error("INVALID_ACTIVITY_UPDATE");
    }

    /**
     * 统一处理非活动发起人修改活动的请求。
     *
     * @return 禁止访问响应
     */
    @ExceptionHandler(ActivityOwnershipException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result<Void> activityOwnershipDenied() {
        return Result.error("FORBIDDEN");
    }

    /**
     * 统一处理活动已处于不可修改的终态。
     *
     * @return 活动状态冲突响应
     */
    @ExceptionHandler(ActivityNotEditableException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> activityNotEditable() {
        return Result.error("ACTIVITY_NOT_EDITABLE");
    }

    /**
     * 统一处理已有有效报名时修改受保护活动信息的请求。
     *
     * @return 活动报名冲突响应
     */
    @ExceptionHandler(ActivityHasRegistrationsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> activityHasRegistrations() {
        return Result.error("ACTIVITY_HAS_ACTIVE_REGISTRATIONS");
    }

    /**
     * 统一处理将人数上限修改到有效报名人数以下的请求。
     *
     * @return 活动人数冲突响应
     */
    @ExceptionHandler(ActivityCapacityBelowRegistrationsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> activityCapacityBelowRegistrations() {
        return Result.error("ACTIVITY_CAPACITY_BELOW_REGISTRATIONS");
    }

    /**
     * 统一处理活动不存在错误。
     *
     * @return 活动不存在响应
     */
    @ExceptionHandler(ActivityNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> activityNotFound() {
        return Result.error("ACTIVITY_NOT_FOUND");
    }

    /**
     * 统一处理尝试重新提交非已拒绝活动的状态冲突。
     *
     * @return 活动状态冲突响应
     */
    @ExceptionHandler(ActivityNotRejectedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> activityNotRejected() {
        return Result.error("ACTIVITY_NOT_REJECTED");
    }

    /**
     * 统一处理不允许取消的活动状态冲突。
     *
     * @return 活动状态冲突响应
     */
    @ExceptionHandler(ActivityNotCancellableException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> activityNotCancellable() {
        return Result.error("ACTIVITY_NOT_CANCELLABLE");
    }

    /**
     * 统一处理活动尚未开始的状态冲突。
     *
     * @return 活动开始时间冲突响应
     */
    @ExceptionHandler(ActivityNotStartedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> activityNotStarted() {
        return Result.error("ACTIVITY_NOT_STARTED");
    }

    /**
     * 统一处理活动发起人尝试报名自己活动的请求。
     *
     * @return 报名业务冲突响应
     */
    @ExceptionHandler(CannotRegisterOwnActivityException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> cannotRegisterOwnActivity() {
        return Result.error("CANNOT_REGISTER_OWN_ACTIVITY");
    }

    /**
     * 统一处理用户重复报名请求。
     *
     * @return 重复报名冲突响应
     */
    @ExceptionHandler(AlreadyRegisteredException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> alreadyRegistered() {
        return Result.error("ALREADY_REGISTERED");
    }

    /**
     * 统一处理当前用户没有指定活动报名记录的请求。
     *
     * @return 报名记录不存在响应
     */
    @ExceptionHandler(RegistrationNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> registrationNotFound() {
        return Result.error("REGISTRATION_NOT_FOUND");
    }

    /**
     * 统一处理活动名额已满的报名请求。
     *
     * @return 名额冲突响应
     */
    @ExceptionHandler(ActivityFullException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> activityFull() {
        return Result.error("ACTIVITY_FULL");
    }

    /**
     * 统一处理报名截止时间已过的请求。
     *
     * @return 报名时间冲突响应
     */
    @ExceptionHandler(RegistrationDeadlinePassedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> registrationDeadlinePassed() {
        return Result.error("REGISTRATION_DEADLINE_PASSED");
    }

    /**
     * 统一处理活动开始后仍进行报名或取消报名的请求。
     *
     * @return 活动时间冲突响应
     */
    @ExceptionHandler(ActivityAlreadyStartedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> activityAlreadyStarted() {
        return Result.error("ACTIVITY_ALREADY_STARTED");
    }
    /**
     * 统一处理活动审核状态冲突。
     *
     * @return 活动状态冲突响应
     */
    @ExceptionHandler(ActivityNotPendingReviewException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> activityNotPendingReview() {
        return Result.error("ACTIVITY_NOT_PENDING_REVIEW");
    }

    /**
     * 统一处理非已发布活动的取消请求。
     *
     * @return 活动状态冲突响应
     */
    @ExceptionHandler(ActivityNotPublishedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> activityNotPublished() {
        return Result.error("ACTIVITY_NOT_PUBLISHED");
    }

    /**
     * 统一处理分类名称重复错误。
     *
     * @return 分类名称冲突响应
     */
    @ExceptionHandler(CategoryNameAlreadyExistsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> categoryNameAlreadyExists() {
        return Result.error("CATEGORY_NAME_EXISTS");
    }

    /**
     * 统一处理分类不存在错误。
     *
     * @return 分类不存在响应
     */
    @ExceptionHandler(CategoryNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> categoryNotFound() {
        return Result.error("CATEGORY_NOT_FOUND");
    }

    /**
     * 统一处理分类业务校验错误。
     *
     * @return 分类请求错误响应
     */
    @ExceptionHandler(InvalidCategoryRequestException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> invalidCategoryRequest() {
        return Result.error("INVALID_CATEGORY_REQUEST");
    }

    /**
     * 统一处理注册参数和用户名冲突之外的注册校验错误。
     *
     * @return 注册请求错误响应
     */
    @ExceptionHandler(InvalidRegisterRequestException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> invalidRegisterRequest() {
        return Result.error("INVALID_REGISTER_REQUEST");
    }

    /**
     * 统一处理用户名重复错误。
     *
     * @return 用户名冲突响应
     */
    @ExceptionHandler(UsernameAlreadyExistsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> usernameAlreadyExists() {
        return Result.error("USERNAME_ALREADY_EXISTS");
    }

    /**
     * 统一处理用户状态参数和业务校验错误。
     *
     * @return 用户状态请求错误响应
     */
    @ExceptionHandler(InvalidUserStatusRequestException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> invalidUserStatusRequest() {
        return Result.error("INVALID_USER_STATUS");
    }

    /**
     * 统一处理个人资料更新请求中的业务校验错误。
     *
     * @return 个人资料请求错误响应
     */
    @ExceptionHandler(InvalidUserProfileRequestException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> invalidUserProfileRequest() {
        return Result.error("INVALID_USER_PROFILE");
    }

    /**
     * 统一处理用户不存在错误。
     *
     * @return 用户不存在响应
     */
    @ExceptionHandler(UserNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> userNotFound() {
        return Result.error("USER_NOT_FOUND");
    }

    /**
     * 统一处理用户状态并发修改冲突。
     *
     * @return 用户状态冲突响应
     */
    @ExceptionHandler(UserStatusUpdateConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> userStatusUpdateConflict() {
        return Result.error("USER_STATUS_UPDATE_CONFLICT");
    }

    /**
     * 统一处理登录凭据无效或账号不可用错误。
     *
     * @return 登录失败响应
     */
    @ExceptionHandler(BadCredentialsException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Result<Void> invalidCredentials() {
        return Result.error("INVALID_CREDENTIALS");
    }

    /**
     * 统一处理请求体格式错误或参数校验失败，并保持各接口既有错误码。
     *
     * @param exception 请求体或参数校验异常
     * @param request 当前 HTTP 请求
     * @return 参数错误响应
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> invalidRequest(Exception exception, HttpServletRequest request) {
        return Result.error(resolveInvalidRequestCode(request.getRequestURI(), request.getMethod()));
    }

    /**
     * 统一处理请求路径变量或查询参数的类型转换错误。
     *
     * @param exception 类型转换异常
     * @param request 当前 HTTP 请求
     * @return 参数错误响应
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> invalidParameterType(MethodArgumentTypeMismatchException exception,
                                             HttpServletRequest request) {
        String requestPath = request.getRequestURI();
        if (requestPath.endsWith("/api/v1/activities")) {
            return Result.error("INVALID_ACTIVITY_QUERY");
        }
        if (requestPath.startsWith("/api/v1/activities/")) {
            return Result.error("INVALID_ACTIVITY_ID");
        }
        if (requestPath.startsWith("/api/v1/admin/activities")) {
            if ("status".equals(exception.getName())) {
                return Result.error("INVALID_ACTIVITY_STATUS");
            }
            return Result.error("INVALID_ACTIVITY_ID");
        }
        return Result.error("INVALID_REQUEST");
    }

    private String resolveInvalidRequestCode(String requestPath, String method) {
        if (requestPath.startsWith("/api/v1/activities/") && "PATCH".equalsIgnoreCase(method)) {
            return "INVALID_ACTIVITY_UPDATE";
        }
        if (requestPath.endsWith("/api/v1/activities")) {
            return "POST".equalsIgnoreCase(method)
                    ? "INVALID_ACTIVITY_REQUEST" : "INVALID_ACTIVITY_QUERY";
        }
        if (requestPath.endsWith("/api/v1/users/me")) {
            return "INVALID_USER_PROFILE";
        }
        if (requestPath.endsWith("/api/v1/auth/login")) {
            return "INVALID_LOGIN_REQUEST";
        }
        if (requestPath.endsWith("/api/v1/auth/register")) {
            return "INVALID_REGISTER_REQUEST";
        }
        if (requestPath.startsWith("/api/v1/admin/categories")) {
            return "INVALID_CATEGORY_REQUEST";
        }
        if (requestPath.startsWith("/api/v1/admin/users")) {
            return "INVALID_USER_STATUS";
        }
        if (requestPath.startsWith("/api/v1/admin/activities/") && requestPath.endsWith("/reject")) {
            return "INVALID_ACTIVITY_REJECTION";
        }
        return "INVALID_REQUEST";
    }
}

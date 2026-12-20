package com.zzyl.backend2.todo.controller;

import com.zzyl.backend2.common.ErrorResponse;
import com.zzyl.backend2.common.security.CurrentUser;
import com.zzyl.backend2.todo.model.TodoCreateRequest;
import com.zzyl.backend2.todo.model.TodoResponse;
import com.zzyl.backend2.todo.model.TodoUpdateRequest;
import com.zzyl.backend2.todo.service.TodoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Todo 增删改查接口（路径前缀 /api/todos，全部需登录）。
 * <p>
 * 每个方法的 CurrentUser 参数由认证解析器注入，userId 不来自请求体/路径，
 * 因此客户端无法指定操作别人的数据；Controller 只做参数转发与 DTO 转换。
 */
@Tag(name = "Todo", description = "Todo 增删改查（仅操作当前登录用户自己的数据，需登录）")
@RestController
@RequestMapping("/api/todos")
public class TodoController {

    private final TodoService todoService;

    public TodoController(TodoService todoService) {
        this.todoService = todoService;
    }

    /** 创建：请求体只有 title/content，归属用户取自 Token */
    @Operation(summary = "创建 Todo", description = "userId 来自当前登录用户，请求体不接受 userId")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "创建成功，返回 Todo 对象"),
            @ApiResponse(responseCode = "400", description = "参数校验失败（VALIDATION_ERROR）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "未认证或 Token 无效（UNAUTHORIZED）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<TodoResponse> create(@Parameter(hidden = true) CurrentUser currentUser,
                                               @Valid @RequestBody TodoCreateRequest request) {
        TodoResponse created = TodoResponse.from(
                todoService.create(currentUser.id(), request.title(), request.content()));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /** 列表：只返回当前用户的数据，实体统一转 TodoResponse */
    @Operation(summary = "查询当前用户的 Todo 列表", description = "按 id 升序返回当前用户的全部 Todo")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "成功，返回 Todo 列表"),
            @ApiResponse(responseCode = "401", description = "未认证或 Token 无效（UNAUTHORIZED）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public List<TodoResponse> list(@Parameter(hidden = true) CurrentUser currentUser) {
        return todoService.findAll(currentUser.id()).stream().map(TodoResponse::from).toList();
    }

    /** 详情：id 非数字时由全局异常处理返回 400 INVALID_REQUEST */
    @Operation(summary = "查询 Todo 详情", description = "不存在或不属于当前用户统一返回 404 TODO_NOT_FOUND")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "成功，返回 Todo 对象"),
            @ApiResponse(responseCode = "400", description = "id 非数字（INVALID_REQUEST）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "未认证或 Token 无效（UNAUTHORIZED）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Todo 不存在或不属于当前用户（TODO_NOT_FOUND）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{id}")
    public TodoResponse get(@Parameter(hidden = true) CurrentUser currentUser,
                            @Parameter(description = "Todo id") @PathVariable Long id) {
        return TodoResponse.from(todoService.findById(currentUser.id(), id));
    }

    /** 部分更新：PATCH 语义，未提供字段保持原值 */
    @Operation(summary = "更新 Todo（部分更新）",
            description = "可只提供 title / content / completed 的任意子集，至少提供一项")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "成功，返回更新后的 Todo 对象"),
            @ApiResponse(responseCode = "400", description = "未提供任何字段或字段不合法（VALIDATION_ERROR）；id 非数字（INVALID_REQUEST）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "未认证或 Token 无效（UNAUTHORIZED）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Todo 不存在或不属于当前用户（TODO_NOT_FOUND）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PatchMapping("/{id}")
    public TodoResponse update(@Parameter(hidden = true) CurrentUser currentUser,
                               @Parameter(description = "Todo id") @PathVariable Long id,
                               @Valid @RequestBody TodoUpdateRequest request) {
        return TodoResponse.from(todoService.update(
                currentUser.id(), id, request.title(), request.content(), request.completed()));
    }

    /** 删除：成功返回 204 无响应体 */
    @Operation(summary = "删除 Todo", description = "不存在或不属于当前用户返回 404 TODO_NOT_FOUND")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "删除成功（无响应体）"),
            @ApiResponse(responseCode = "400", description = "id 非数字（INVALID_REQUEST）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "未认证或 Token 无效（UNAUTHORIZED）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Todo 不存在或不属于当前用户（TODO_NOT_FOUND）",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@Parameter(hidden = true) CurrentUser currentUser,
                                       @Parameter(description = "Todo id") @PathVariable Long id) {
        todoService.delete(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
}

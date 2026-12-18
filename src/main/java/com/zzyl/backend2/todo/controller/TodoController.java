package com.zzyl.backend2.todo.controller;

import com.zzyl.backend2.common.security.CurrentUser;
import com.zzyl.backend2.todo.model.TodoCreateRequest;
import com.zzyl.backend2.todo.model.TodoResponse;
import com.zzyl.backend2.todo.model.TodoUpdateRequest;
import com.zzyl.backend2.todo.service.TodoService;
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

@RestController
@RequestMapping("/api/todos")
public class TodoController {

    private final TodoService todoService;

    public TodoController(TodoService todoService) {
        this.todoService = todoService;
    }

    @PostMapping
    public ResponseEntity<TodoResponse> create(CurrentUser currentUser,
                                               @Valid @RequestBody TodoCreateRequest request) {
        TodoResponse created = TodoResponse.from(
                todoService.create(currentUser.id(), request.title(), request.content()));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public List<TodoResponse> list(CurrentUser currentUser) {
        return todoService.findAll(currentUser.id()).stream().map(TodoResponse::from).toList();
    }

    @GetMapping("/{id}")
    public TodoResponse get(CurrentUser currentUser, @PathVariable Long id) {
        return TodoResponse.from(todoService.findById(currentUser.id(), id));
    }

    @PatchMapping("/{id}")
    public TodoResponse update(CurrentUser currentUser, @PathVariable Long id,
                               @Valid @RequestBody TodoUpdateRequest request) {
        return TodoResponse.from(todoService.update(
                currentUser.id(), id, request.title(), request.content(), request.completed()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(CurrentUser currentUser, @PathVariable Long id) {
        todoService.delete(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
}

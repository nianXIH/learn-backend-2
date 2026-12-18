package com.zzyl.backend2.todo.model;

import java.time.Instant;

public class Todo {

    private Long id;
    private String title;
    private String content;
    private boolean completed;
    private Instant createdAt;
    private Instant updatedAt;

    public Todo() {
    }

    public Todo copy() {
        Todo copy = new Todo();
        copy.setId(this.id);
        copy.setTitle(this.title);
        copy.setContent(this.content);
        copy.setCompleted(this.completed);
        copy.setCreatedAt(this.createdAt);
        copy.setUpdatedAt(this.updatedAt);
        return copy;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}

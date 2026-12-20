package com.zzyl.backend2.todo.repository;

import com.zzyl.backend2.todo.model.Todo;

import java.util.List;
import java.util.Optional;

/**
 * Todo 仓储接口（数据访问抽象）。
 * <p>
 * 除 save 外所有方法都带 userId 条件，把“只能操作自己的数据”下沉到数据访问层，
 * 即使 Service 漏判也不会读到/改到别人的数据。当前唯一实现：MyBatisPlusTodoRepository。
 */
public interface TodoRepository {

    /** 保存：id 为空则插入，否则更新 */
    Todo save(Todo todo);

    /** 按 id + 归属用户查询，双条件保证数据隔离 */
    Optional<Todo> findByIdAndUserId(Long id, Long userId);

    /** 查询某用户的全部 Todo，按 id 升序 */
    List<Todo> findByUserId(Long userId);

    /** 按 id + 归属用户删除；返回是否真的删到一行 */
    boolean deleteByIdAndUserId(Long id, Long userId);
}

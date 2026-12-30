package com.example.tasktracker.service;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.exception.NotFoundException;

@Transactional
public abstract class AbstractBaseEntityServiceImpl<T, ID> {

    private static final Sort BY_ID = Sort.by("id");

    private final JpaRepository<T, ID> repository;
    private final String entityName;

    protected AbstractBaseEntityServiceImpl(JpaRepository<T, ID> repository, String entityName) {
        this.repository = repository;
        this.entityName = entityName;
    }

    protected T findOrThrow(ID id, String field) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException(entityName, id, field));
    }

    protected List<T> findAllOrderedById() {
        return repository.findAll(BY_ID);
    }

    protected T persist(T entity) {
        return repository.saveAndFlush(entity);
    }
}

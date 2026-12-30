package com.example.library.service;

import java.util.List;

import com.example.library.exception.ResourceNotFoundException;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

@Transactional(readOnly = true)
public abstract class AbstractBaseEntityServiceImpl<T, ID> implements EntityService<T, ID> {

    private final JpaRepository<T, ID> repository;
    private final String entityName;

    protected AbstractBaseEntityServiceImpl(JpaRepository<T, ID> repository, String entityName) {
        this.repository = repository;
        this.entityName = entityName;
    }

    @Override
    public T getRequired(ID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException(entityName, id));
    }

    @Override
    public List<T> findAll() {
        return repository.findAll();
    }

    protected JpaRepository<T, ID> repository() {
        return repository;
    }

    protected String entityName() {
        return entityName;
    }
}

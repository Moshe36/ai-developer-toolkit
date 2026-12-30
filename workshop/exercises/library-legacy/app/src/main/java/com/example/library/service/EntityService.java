package com.example.library.service;

import java.util.List;

public interface EntityService<T, ID> {

    T getRequired(ID id);

    List<T> findAll();
}

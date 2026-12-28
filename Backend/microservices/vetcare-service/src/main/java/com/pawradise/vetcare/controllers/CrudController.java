package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.entities.Identified;
import com.pawradise.vetcare.services.CrudService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.List;

abstract class CrudController<T extends Identified> {

    private final CrudService<T> service;

    CrudController(CrudService<T> service) {
        this.service = service;
    }

    @GetMapping
    public List<T> all() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public T one(@PathVariable("id") Long id) {
        return service.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public T create(@Valid @RequestBody T body) {
        return service.create(body);
    }

    @PutMapping("/{id}")
    public T update(@PathVariable("id") Long id, @Valid @RequestBody T body) {
        return service.update(id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }
}

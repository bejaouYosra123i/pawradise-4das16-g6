package com.pawradise.vetcare.controllers;

import io.swagger.v3.oas.annotations.Operation;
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

/** Q is the request DTO, R the response DTO: entities never cross the API. */
abstract class CrudController<T extends Identified, Q, R> {

    private final CrudService<T> service;

    CrudController(CrudService<T> service) {
        this.service = service;
    }

    abstract T toEntity(Q request);

    abstract R toResponse(T entity);

    @Operation(summary = "List all items")
    @GetMapping
    public List<R> all() {
        return service.findAll().stream().map(this::toResponse).toList();
    }

    @Operation(summary = "Get an item by id")
    @GetMapping("/{id}")
    public R one(@PathVariable("id") Long id) {
        return toResponse(service.findById(id));
    }

    @Operation(summary = "Create an item")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public R create(@Valid @RequestBody Q body) {
        return toResponse(service.create(toEntity(body)));
    }

    @Operation(summary = "Replace an item")
    @PutMapping("/{id}")
    public R update(@PathVariable("id") Long id, @Valid @RequestBody Q body) {
        return toResponse(service.update(id, toEntity(body)));
    }

    @Operation(summary = "Delete an item")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }
}

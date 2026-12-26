package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.entities.*;
import com.pawradise.vetcare.exceptions.*;
import com.pawradise.vetcare.repositories.*;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

abstract class CrudController<T extends Identified> {
    private final JpaRepository<T, Long> repo;
    CrudController(JpaRepository<T, Long> repo) { this.repo = repo; }

    @GetMapping
    public List<T> all() { return repo.findAll(); }

    @PostMapping
    public T create(@Valid @RequestBody T body) {
        body.setId(null);
        try { return repo.save(body); }
        catch (DataIntegrityViolationException e) { throw new ConflictException("Duplicate or invalid data"); }
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable("id") Long id) {
        try { repo.deleteById(id); }
        catch (DataIntegrityViolationException e) { throw new ConflictException("Still used by other data"); }
    }
}

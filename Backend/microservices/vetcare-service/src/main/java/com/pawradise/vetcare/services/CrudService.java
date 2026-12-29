package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.Identified;
import com.pawradise.vetcare.exceptions.ConflictException;
import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Business layer shared by the reference data: clinics, veterinarians, specialties. */
public abstract class CrudService<T extends Identified> {

    private final JpaRepository<T, Long> repo;
    private final String resource;

    protected CrudService(JpaRepository<T, Long> repo, String resource) {
        this.repo = repo;
        this.resource = resource;
    }

    public List<T> findAll() {
        return repo.findAll();
    }

    public T findById(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(resource + " " + id + " not found"));
    }

    public T create(T body) {
        body.setId(null);
        resolveReferences(body);
        return save(body);
    }

    public T update(Long id, T body) {
        findById(id);
        body.setId(id);
        resolveReferences(body);
        return save(body);
    }

    /** Replaces id-only references with the stored entities: 404 if one does not exist. */
    protected void resolveReferences(T body) {
    }

    protected static <E> E required(JpaRepository<E, Long> references, Long id, String name) {
        return references.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(name + " " + id + " not found"));
    }

    public void delete(Long id) {
        T existing = findById(id);
        try {
            repo.delete(existing);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException(resource + " " + id + " is still used by other data");
        }
    }

    private T save(T body) {
        try {
            return repo.save(body);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("Duplicate or invalid data for " + resource);
        }
    }
}

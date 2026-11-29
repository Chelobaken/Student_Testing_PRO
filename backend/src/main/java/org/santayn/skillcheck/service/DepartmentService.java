package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.department.Department;
import org.santayn.skillcheck.repository.DepartmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    @Transactional(readOnly = true)
    public List<Department> findAll() {
        return departmentRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Department get(Integer id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Department not found: " + id));
    }

    @Transactional
    public Department create(String name, String code, String description) {
        String normalizedCode = normalizeCode(code);
        if (departmentRepository.existsByCode(normalizedCode)) {
            throw new AuthConflictException("Department code already exists: " + normalizedCode);
        }

        Department department = new Department();
        department.setName(requireText(name, "Name"));
        department.setCode(normalizedCode);
        department.setDescription(trimToNull(description));
        return departmentRepository.save(department);
    }

    @Transactional
    public Department update(Integer id, String name, String code, String description) {
        Department department = get(id);
        if (name != null) {
            department.setName(requireText(name, "Name"));
        }
        if (code != null) {
            String normalizedCode = normalizeCode(code);
            if (!normalizedCode.equals(department.getCode()) && departmentRepository.existsByCode(normalizedCode)) {
                throw new AuthConflictException("Department code already exists: " + normalizedCode);
            }
            department.setCode(normalizedCode);
        }
        department.setDescription(trimToNull(description));
        return department;
    }

    @Transactional
    public void delete(Integer id) {
        Department department = get(id);
        departmentRepository.delete(department);
    }

    private static String normalizeCode(String code) {
        return requireText(code, "Code").toLowerCase(Locale.ROOT);
    }

    static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required.");
        }
        return value.trim();
    }

    static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}

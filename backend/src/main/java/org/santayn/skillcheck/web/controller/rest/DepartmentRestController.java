package org.santayn.skillcheck.web.controller.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.santayn.skillcheck.service.DepartmentSkillService;
import org.santayn.skillcheck.service.DepartmentService;
import org.santayn.skillcheck.web.dto.platform.ApiResponses;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/departments")
public class DepartmentRestController {

    private final DepartmentService departmentService;
    private final DepartmentSkillService departmentSkillService;

    public DepartmentRestController(DepartmentService departmentService,
                                 DepartmentSkillService departmentSkillService) {
        this.departmentService = departmentService;
        this.departmentSkillService = departmentSkillService;
    }

    @GetMapping
    public List<ApiResponses.DepartmentResponse> all() {
        return ApiResponses.list(departmentService.findAll(), ApiResponses::department);
    }

    @GetMapping("/{id}")
    public ApiResponses.DepartmentResponse one(@PathVariable Integer id) {
        return ApiResponses.department(departmentService.get(id));
    }

    @GetMapping("/{id}/skills")
    public List<ApiResponses.SkillResponse> skills(@PathVariable Integer id) {
        return ApiResponses.list(departmentSkillService.findSkillsByDepartment(id), ApiResponses::skill);
    }

    @PostMapping
    public ApiResponses.DepartmentResponse create(@Valid @RequestBody DepartmentRequest request) {
        return ApiResponses.department(departmentService.create(request.name(), request.code(), request.description()));
    }

    @PutMapping("/{id}")
    public ApiResponses.DepartmentResponse update(@PathVariable Integer id, @Valid @RequestBody DepartmentRequest request) {
        return ApiResponses.department(departmentService.update(id, request.name(), request.code(), request.description()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        departmentService.delete(id);
    }

    @PostMapping("/{departmentId}/skills/{skillId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void linkSkill(@PathVariable Integer departmentId,
                            @PathVariable Integer skillId) {
        departmentSkillService.link(departmentId, skillId);
    }

    @DeleteMapping("/{departmentId}/skills/{skillId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlinkSkill(@PathVariable Integer departmentId,
                              @PathVariable Integer skillId) {
        departmentSkillService.unlink(departmentId, skillId);
    }

    public record DepartmentRequest(
            @NotBlank @Size(max = 200) String name,
            @NotBlank @Size(max = 50) String code,
            @Size(max = 1000) String description
    ) {
    }
}

package org.santayn.skillcheck.web.controller.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.santayn.skillcheck.service.DepartmentSkillService;
import org.santayn.skillcheck.service.SkillService;
import org.santayn.skillcheck.web.dto.platform.ApiResponses;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/skills")
public class SkillRestController {

    private final SkillService skillService;
    private final DepartmentSkillService departmentSkillService;

    public SkillRestController(SkillService skillService,
                                 DepartmentSkillService departmentSkillService) {
        this.skillService = skillService;
        this.departmentSkillService = departmentSkillService;
    }

    @GetMapping
    public List<ApiResponses.SkillResponse> all(@RequestParam(required = false) Integer departmentId) {
        return ApiResponses.list(
                departmentId == null ? skillService.findAll() : departmentSkillService.findSkillsByDepartment(departmentId),
                ApiResponses::skill
        );
    }

    @GetMapping("/{id}")
    public ApiResponses.SkillResponse one(@PathVariable Integer id) {
        return ApiResponses.skill(skillService.get(id));
    }

    @GetMapping("/{id}/departments")
    public List<ApiResponses.DepartmentResponse> departments(@PathVariable Integer id) {
        return ApiResponses.list(departmentSkillService.findDepartmentsBySkill(id), ApiResponses::department);
    }

    @PostMapping
    public ApiResponses.SkillResponse create(@Valid @RequestBody SkillRequest request) {
        return ApiResponses.skill(skillService.create(request.name(), request.description()));
    }

    @PutMapping("/{id}")
    public ApiResponses.SkillResponse update(@PathVariable Integer id, @Valid @RequestBody SkillRequest request) {
        return ApiResponses.skill(skillService.update(id, request.name(), request.description()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        skillService.delete(id);
    }

    public record SkillRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 1000) String description
    ) {
    }
}

package org.santayn.skillcheck.web.controller.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.santayn.skillcheck.service.TeamService;
import org.santayn.skillcheck.web.dto.platform.ApiResponses;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/teams")
public class TeamRestController {

    private final TeamService teamService;

    public TeamRestController(TeamService teamService) {
        this.teamService = teamService;
    }

    @GetMapping
    public List<ApiResponses.TeamResponse> all(@RequestParam(required = false) Integer departmentId) {
        return ApiResponses.list(teamService.findAll(departmentId), ApiResponses::team);
    }

    @GetMapping("/{id}")
    public ApiResponses.TeamResponse one(@PathVariable Integer id) {
        return ApiResponses.team(teamService.get(id));
    }

    @PostMapping
    public ApiResponses.TeamResponse create(@Valid @RequestBody TeamRequest request) {
        return ApiResponses.team(teamService.create(request.name(), request.code(), request.departmentId()));
    }

    @PutMapping("/{id}")
    public ApiResponses.TeamResponse update(@PathVariable Integer id, @Valid @RequestBody TeamRequest request) {
        return ApiResponses.team(teamService.update(id, request.name(), request.code(), request.departmentId()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        teamService.delete(id);
    }

    public record TeamRequest(
            @NotBlank @Size(max = 200) String name,
            @NotBlank @Size(max = 50) String code,
            @NotNull Integer departmentId
    ) {
    }
}

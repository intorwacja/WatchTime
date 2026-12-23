package com.intor.watchtime.controller;

import com.intor.watchtime.dto.request.UpdateRoleRequest;
import com.intor.watchtime.dto.response.AdminStatsResponse;
import com.intor.watchtime.dto.response.AdminUserPageResponse;
import com.intor.watchtime.service.AdminService;
import com.intor.watchtime.service.UserFilter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/stats")
    public AdminStatsResponse getStats(@RequestParam(defaultValue = "UTC") String zone,
                                       @RequestParam(defaultValue = "30") @Min(1) @Max(90) int days) {
        return adminService.getStats(zone, days);
    }

    @GetMapping("/users")
    public AdminUserPageResponse getUsers(
            @RequestParam(defaultValue = "") String query,
            @RequestParam(defaultValue = "ALL") UserFilter filter,
            @PageableDefault(sort = "joined", direction = Sort.Direction.DESC) Pageable pageable) {
        return adminService.getUsers(query, filter, pageable);
    }

    @PutMapping("/users/{id}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateRole(@PathVariable UUID id, @Valid @RequestBody UpdateRoleRequest request) {
        adminService.updateRole(id, request.role());
    }
}

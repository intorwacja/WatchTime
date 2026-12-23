package com.intor.watchtime.controller;

import com.intor.watchtime.dto.response.AdminStatsResponse;
import com.intor.watchtime.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/stats")
    public AdminStatsResponse getStats(@RequestParam(defaultValue = "UTC") String zone,
                                       @RequestParam(defaultValue = "30") int days) {
        return adminService.getStats(zone, days);
    }
}

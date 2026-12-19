package com.best4u.backend.stats;

import com.best4u.backend.common.Best4UResponse;
import com.best4u.backend.security.AuthUtil;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// /admin/** and /seller/** are role-restricted in SecurityConfig.
@RestController
public class StatsController {
    private final StatsService stats;

    public StatsController(StatsService stats) {
        this.stats = stats;
    }

    @GetMapping("/seller/stats")
    public Best4UResponse<Map<String, Object>> seller() {
        return Best4UResponse.ok(stats.forSeller(AuthUtil.currentUserId()));
    }

    @GetMapping("/admin/stats")
    public Best4UResponse<Map<String, Object>> admin() {
        return Best4UResponse.ok(stats.forAdmin());
    }
}

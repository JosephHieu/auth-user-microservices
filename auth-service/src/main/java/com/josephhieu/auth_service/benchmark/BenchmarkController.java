package com.josephhieu.auth_service.benchmark;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("internal")
@RequiredArgsConstructor
public class BenchmarkController {

    private final BenchmarkService benchmarkService;

    @PostMapping("/generate-users")
    public String generateUsers(@RequestParam(defaultValue = "1000") int count) {

        benchmarkService.generateUsers(count);

        return "Started";
    }
}

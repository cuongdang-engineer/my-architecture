package com.example.luckydraw.dashboard.dto;

import java.util.List;

public record CheckResult(String invariant, boolean passed, List<String> violations) {
}

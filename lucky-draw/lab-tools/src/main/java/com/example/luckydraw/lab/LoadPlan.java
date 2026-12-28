package com.example.luckydraw.lab;

import java.util.List;

public record LoadPlan(List<String> urls, int rate, int seconds, int players, int copies) {
}

package com.example.luckydraw.controller;

import com.example.luckydraw.dto.PlayerResponse;
import com.example.luckydraw.dto.SpinRequest;
import com.example.luckydraw.dto.SpinResponse;
import com.example.luckydraw.service.PlayerService;
import com.example.luckydraw.service.SpinService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/players/{playerId}")
public class PlayerController {

    private final PlayerService playerService;
    private final SpinService spinService;

    PlayerController(PlayerService playerService, SpinService spinService) {
        this.playerService = playerService;
        this.spinService = spinService;
    }

    @GetMapping
    PlayerResponse getPlayer(@PathVariable String playerId) {
        return playerService.getPlayer(playerId);
    }

    @PostMapping("/spins")
    SpinResponse spin(@PathVariable String playerId, @Valid @RequestBody SpinRequest request) {
        return spinService.spin(playerId, request.requestId());
    }
}

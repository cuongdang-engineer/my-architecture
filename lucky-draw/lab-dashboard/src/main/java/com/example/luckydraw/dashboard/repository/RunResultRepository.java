package com.example.luckydraw.dashboard.repository;

import com.example.luckydraw.dashboard.config.LabProperties;
import com.example.luckydraw.dashboard.dto.RunResult;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class RunResultRepository {

    private static final String EXTENSION = ".json";

    private final Path directory;
    private final JsonMapper jsonMapper;

    RunResultRepository(LabProperties labProperties, JsonMapper jsonMapper) {
        this.directory = labProperties.resultsDirectory();
        this.jsonMapper = jsonMapper;
    }

    public void saveResult(RunResult result) {
        try {
            Files.createDirectories(directory);
            jsonMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(directory.resolve(result.runId() + EXTENSION).toFile(), result);
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot save the result", exception);
        }
    }

    public List<RunResult> findResultsNewestFirst() {
        if (Files.notExists(directory)) {
            return List.of();
        }
        try (var files = Files.list(directory)) {
            return files.filter(file -> file.toString().endsWith(EXTENSION))
                    .map(file -> jsonMapper.readValue(file.toFile(), RunResult.class))
                    .sorted(Comparator.comparing(RunResult::startedAt).reversed())
                    .toList();
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot read the results", exception);
        }
    }

    public Optional<RunResult> findResult(String runId) {
        return findResultsNewestFirst().stream()
                .filter(result -> result.runId().equals(runId))
                .findFirst();
    }
}

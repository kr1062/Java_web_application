package ru.tax.taxsystem.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

@RestController
@RequestMapping("/api/v1/declarations")
public class FileController {
    private final Path uploadDir = Paths.get("uploads").toAbsolutePath().normalize();

    public FileController() {
        try { Files.createDirectories(uploadDir); } catch (IOException e) { throw new RuntimeException(e); }
    }

    @PostMapping("/{id}/file")
    public ResponseEntity<?> uploadFile(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        try {
            String fileName = id + "_" + System.currentTimeMillis() + "_" + file.getOriginalFilename();
            Path target = uploadDir.resolve(fileName);
            file.transferTo(target.toFile());
            return ResponseEntity.ok(Map.of("fileName", fileName, "originalName", file.getOriginalFilename()));
        } catch (IOException e) {
            return ResponseEntity.status(500).body(Map.of("message", "Ошибка загрузки: " + e.getMessage()));
        }
    }

    @GetMapping("/{id}/files")
    public ResponseEntity<?> getFiles(@PathVariable Long id) {
        List<Map<String, String>> files = new ArrayList<>();
        try {
            Files.list(uploadDir)
                    .filter(p -> p.getFileName().toString().startsWith(id + "_"))
                    .forEach(p -> files.add(Map.of(
                            "name", p.getFileName().toString().replaceFirst(id + "_\\d+_", ""),
                            "path", "/api/v1/declarations/" + id + "/file/" + p.getFileName().toString()
                    )));
        } catch (IOException ignored) {}
        return ResponseEntity.ok(files);
    }

    @GetMapping("/{id}/file/{fileName}")
    public ResponseEntity<byte[]> downloadFile(@PathVariable Long id, @PathVariable String fileName) {
        try {
            Path file = uploadDir.resolve(fileName);
            byte[] content = Files.readAllBytes(file);
            return ResponseEntity.ok().body(content);
        } catch (IOException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
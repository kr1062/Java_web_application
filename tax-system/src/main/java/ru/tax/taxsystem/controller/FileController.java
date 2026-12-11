package ru.tax.taxsystem.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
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
                    .forEach(p -> {
                        String fullName = p.getFileName().toString();
                        String originalName = fullName.replaceFirst(id + "_\\d+_", "");
                        files.add(Map.of(
                                "name", originalName,
                                "fileName", fullName,
                                "path", "/api/v1/declarations/" + id + "/file/" + fullName
                        ));
                    });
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

    @DeleteMapping("/{id}/file/{fileName}")
    public ResponseEntity<?> deleteFile(@PathVariable Long id, @PathVariable String fileName) {
        try {
            Path file = uploadDir.resolve(fileName);
            if (Files.exists(file) && fileName.startsWith(id + "_")) {
                Files.delete(file);
                return ResponseEntity.ok(Map.of("message", "Файл удален"));
            }
            return ResponseEntity.status(404).body(Map.of("message", "Файл не найден"));
        } catch (IOException e) {
            return ResponseEntity.status(500).body(Map.of("message", "Ошибка удаления: " + e.getMessage()));
        }
    }
}
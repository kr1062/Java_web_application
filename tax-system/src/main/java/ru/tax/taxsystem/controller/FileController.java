package ru.tax.taxsystem.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.tax.taxsystem.exception.BusinessException;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.security.TaxpayerAccessGuard;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Stream;

/**
 * Файлы, приложенные к декларациям. Хранятся в каталоге app.upload-dir под именем
 * «{id декларации}_{время}_{исходное имя}».
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/declarations")
@Tag(name = "Файлы деклараций", description = "Загрузка, просмотр списка, скачивание и удаление файлов декларации")
public class FileController {
    static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "doc", "docx", "xls", "xlsx", "jpg", "jpeg", "png");

    private final Path uploadDir;
    private final TaxpayerAccessGuard accessGuard;

    public FileController(@Value("${app.upload-dir:uploads}") String uploadDir, TaxpayerAccessGuard accessGuard) {
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.accessGuard = accessGuard;
        try {
            Files.createDirectories(this.uploadDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось создать каталог для файлов " + this.uploadDir, e);
        }
    }

    @PostMapping(value = "/{id}/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Загрузить файл декларации (pdf, doc, docx, xls, xlsx, jpg, png; до 10 МБ)")
    public ResponseEntity<Map<String, String>> uploadFile(@PathVariable Long id, @RequestParam("file") MultipartFile file,
                                                          Authentication authentication) throws IOException {
        accessGuard.checkDeclaration(id, authentication);
        if (file.isEmpty()) {
            throw new BusinessException("Файл пустой");
        }
        String original = Paths.get(Objects.requireNonNullElse(file.getOriginalFilename(), "file")).getFileName().toString()
                .replaceAll("[\\\\/:*?\"<>|]", "_");
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessException("Недопустимый тип файла. Разрешены: " + String.join(", ", new TreeSet<>(ALLOWED_EXTENSIONS)));
        }
        String fileName = id + "_" + System.currentTimeMillis() + "_" + original;
        file.transferTo(resolve(fileName));
        log.info("К декларации {} загружен файл {} ({} байт)", id, original, file.getSize());
        return ResponseEntity.ok(Map.of("fileName", fileName, "originalName", original));
    }

    @GetMapping("/{id}/files")
    @Operation(summary = "Список файлов декларации")
    public ResponseEntity<List<Map<String, String>>> getFiles(@PathVariable Long id, Authentication authentication) throws IOException {
        accessGuard.checkDeclaration(id, authentication);
        List<Map<String, String>> files = new ArrayList<>();
        String prefix = id + "_";
        try (Stream<Path> stream = Files.list(uploadDir)) {
            stream.map(p -> p.getFileName().toString())
                    .filter(name -> name.startsWith(prefix))
                    .sorted()
                    .forEach(fullName -> files.add(Map.of(
                            "name", fullName.replaceFirst("^" + id + "_\\d+_", ""),
                            "fileName", fullName,
                            "path", "/api/v1/declarations/" + id + "/file/" + fullName)));
        }
        return ResponseEntity.ok(files);
    }

    @GetMapping("/{id}/file/{fileName}")
    @Operation(summary = "Скачать файл декларации")
    public ResponseEntity<byte[]> downloadFile(@PathVariable Long id, @PathVariable String fileName,
                                               Authentication authentication) throws IOException {
        accessGuard.checkDeclaration(id, authentication);
        Path file = existingFile(id, fileName);
        String original = fileName.replaceFirst("^" + id + "_\\d+_", "");
        MediaType type = MediaTypeFactory.getMediaType(original).orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(original, StandardCharsets.UTF_8).build().toString())
                .body(Files.readAllBytes(file));
    }

    @DeleteMapping("/{id}/file/{fileName}")
    @Operation(summary = "Удалить файл декларации")
    public ResponseEntity<Map<String, String>> deleteFile(@PathVariable Long id, @PathVariable String fileName,
                                                          Authentication authentication) throws IOException {
        accessGuard.checkDeclaration(id, authentication);
        Files.delete(existingFile(id, fileName));
        log.info("Из декларации {} удалён файл {}", id, fileName);
        return ResponseEntity.ok(Map.of("message", "Файл удалён"));
    }

    /** Защита от обхода каталога: имя файла не может выводить за пределы uploadDir и должно принадлежать декларации. */
    private Path existingFile(Long id, String fileName) {
        if (!fileName.startsWith(id + "_")) {
            throw new EntityNotFoundException("Файл не найден");
        }
        Path file = resolve(fileName);
        if (!Files.isRegularFile(file)) {
            throw new EntityNotFoundException("Файл не найден");
        }
        return file;
    }

    private Path resolve(String fileName) {
        Path file = uploadDir.resolve(fileName).normalize();
        if (!file.getParent().equals(uploadDir)) {
            throw new BusinessException("Недопустимое имя файла");
        }
        return file;
    }
}

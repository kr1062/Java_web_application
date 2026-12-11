package ru.tax.taxsystem.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import ru.tax.taxsystem.exception.AccessForbiddenException;
import ru.tax.taxsystem.exception.BusinessException;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.security.TaxpayerAccessGuard;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

@DisplayName("FileController: файлы деклараций и защита от обхода каталога")
class FileControllerTest {
    @TempDir Path root;
    private Path uploads;
    private FileController controller;
    private final TaxpayerAccessGuard guard = mock(TaxpayerAccessGuard.class);

    @BeforeEach
    void setUp() {
        uploads = root.resolve("uploads");
        controller = new FileController(uploads.toString(), guard);
    }

    private static MockMultipartFile file(String name, String content) {
        return new MockMultipartFile("file", name, "application/octet-stream", content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("Загрузка, список, скачивание и удаление файла")
    void fullCycle() throws Exception {
        String stored = controller.uploadFile(4L, file("Декларация 2026.pdf", "PDF"), null).getBody().get("fileName");

        List<Map<String, String>> files = controller.getFiles(4L, null).getBody();
        assertThat(files).hasSize(1);
        assertThat(files.get(0).get("name")).isEqualTo("Декларация 2026.pdf");
        assertThat(controller.getFiles(5L, null).getBody()).isEmpty();

        ResponseEntity<byte[]> download = controller.downloadFile(4L, stored, null);
        assertThat(new String(download.getBody(), StandardCharsets.UTF_8)).isEqualTo("PDF");
        assertThat(download.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("attachment").contains("UTF-8");

        controller.deleteFile(4L, stored, null);
        assertThat(Files.list(uploads)).isEmpty();
    }

    @Test
    @DisplayName("Путь в имени загружаемого файла отбрасывается — файл остаётся в каталоге загрузок")
    void uploadStripsPath() throws Exception {
        String stored = controller.uploadFile(4L, file("../../evil.pdf", "x"), null).getBody().get("fileName");

        assertThat(stored).endsWith("_evil.pdf");
        assertThat(Files.exists(uploads.resolve(stored))).isTrue();
        assertThat(Files.exists(root.resolve("evil.pdf"))).isFalse();
    }

    @Test
    @DisplayName("Скачивание с «../» в имени запрещено")
    void downloadTraversalBlocked() throws Exception {
        Files.writeString(root.resolve("secret.txt"), "секрет");

        assertThatThrownBy(() -> controller.downloadFile(4L, "4_../secret.txt", null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Файл другой декларации и несуществующий файл — 404")
    void foreignOrMissingFile() throws Exception {
        String stored = controller.uploadFile(4L, file("a.png", "img"), null).getBody().get("fileName");

        assertThatThrownBy(() -> controller.downloadFile(5L, stored, null)).isInstanceOf(EntityNotFoundException.class);
        assertThatThrownBy(() -> controller.deleteFile(4L, "4_1_missing.pdf", null)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    @DisplayName("Недопустимое расширение и пустой файл отклоняются")
    void invalidFiles() {
        assertThatThrownBy(() -> controller.uploadFile(4L, file("virus.exe", "MZ"), null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Недопустимый тип файла");
        assertThatThrownBy(() -> controller.uploadFile(4L, file("noext", "x"), null))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> controller.uploadFile(4L, file("empty.pdf", ""), null))
                .isInstanceOf(BusinessException.class).hasMessage("Файл пустой");
    }

    @Test
    @DisplayName("Проверка прав выполняется до работы с файлами")
    void accessCheckedFirst() {
        doThrow(new AccessForbiddenException("Доступ разрешён только к собственным данным"))
                .when(guard).checkDeclaration(eq(1L), any());

        assertThatThrownBy(() -> controller.uploadFile(1L, file("a.pdf", "x"), null)).isInstanceOf(AccessForbiddenException.class);
        assertThatThrownBy(() -> controller.getFiles(1L, null)).isInstanceOf(AccessForbiddenException.class);
    }
}

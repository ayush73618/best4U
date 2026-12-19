package com.best4u.backend.storage;

import com.best4u.backend.common.ApiException;
import com.best4u.backend.storage.impl.LocalImageStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LocalImageStorageServiceTest {

    private LocalImageStorageService service(Path dir) {
        var s = new LocalImageStorageService();
        ReflectionTestUtils.setField(s, "uploadDir", dir.toString());
        ReflectionTestUtils.setField(s, "publicPath", "/api/uploads/products");
        return s;
    }

    @Test
    void acceptsRealPngAndIgnoresClientExtension(@TempDir Path dir) throws Exception {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        var file = new MockMultipartFile("images", "evil.html", "image/png", png);
        List<String> urls = service(dir).storeAll(List.of(file));
        assertTrue(urls.get(0).endsWith(".png"));
    }

    @Test
    void rejectsHtmlDisguisedAsImage(@TempDir Path dir) {
        var file = new MockMultipartFile("images", "x.png", "image/png", "<html><script>1</script></html>".getBytes());
        assertThrows(ApiException.class, () -> service(dir).storeAll(List.of(file)));
    }

    @Test
    void rejectsTooManyFiles(@TempDir Path dir) {
        byte[] jpg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 0, 0};
        var files = java.util.stream.IntStream.range(0, 11)
                .mapToObj(i -> (org.springframework.web.multipart.MultipartFile)
                        new MockMultipartFile("images", "a.jpg", "image/jpeg", jpg))
                .toList();
        assertThrows(ApiException.class, () -> service(dir).storeAll(files));
    }
}

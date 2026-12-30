package com.evfleet.host;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnvReaderTest {

    @TempDir Path folder;

    private Map<String, String> read(String content) throws IOException {
        Path file = folder.resolve(".env");
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return EnvReader.read(file);
    }

    @Test
    void doc_cap_ten_va_gia_tri() throws IOException {
        assertThat(read("DATABASE_URL=postgresql://a/b\n")).containsEntry("DATABASE_URL", "postgresql://a/b");
    }

    @Test
    void bo_tien_to_export() throws IOException {
        assertThat(read("export CACHE_BACKEND=memory\n")).containsEntry("CACHE_BACKEND", "memory");
    }

    @Test
    void bo_cap_dau_nhay() throws IOException {
        assertThat(read("CACHE_BACKEND=\"memory\"\n")).containsEntry("CACHE_BACKEND", "memory");
        assertThat(read("CACHE_BACKEND='memory'\n")).containsEntry("CACHE_BACKEND", "memory");
    }

    @Test
    void bo_qua_dong_chu_thich_va_dong_trong() throws IOException {
        assertThat(read("# CACHE_BACKEND=redis\n\nCACHE_BACKEND=memory\n"))
                .containsEntry("CACHE_BACKEND", "memory");
    }

    @Test
    void gia_tri_co_dau_bang_van_giu_nguyen() throws IOException {
        assertThat(read("REDIS_URL=redis://:a=b@127.0.0.1:6379/0\n"))
                .containsEntry("REDIS_URL", "redis://:a=b@127.0.0.1:6379/0");
    }

    @Test
    void khong_co_file_thi_tra_ve_bien_moi_truong() {
        assertThat(EnvReader.read(folder.resolve("khong-co-that"))).isNotNull();
    }
}

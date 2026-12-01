package com.booktalk.common.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** LocalFileStorage: 서버가 정한 이름, 저장 폴더 밖 경로 거절, 이 저장소 주소만 지우기 */
class LocalFileStorageTest {

    @TempDir
    Path base;

    @Test
    void 폴더_아래에_UUID_이름으로_저장하고_files_주소를_돌려준다() throws IOException {
        LocalFileStorage storage = storage(base.resolve("uploads"));
        String url = storage.store("covers", "png", new byte[]{1, 2, 3});
        assertThat(url).matches("/files/covers/[0-9a-f-]{36}\\.png");
        Path saved = base.resolve("uploads").resolve(url.substring("/files/".length()));
        assertThat(Files.readAllBytes(saved)).containsExactly(1, 2, 3);

        storage.delete(url);
        assertThat(saved).doesNotExist();
        storage.delete(url); // 이미 없어도 조용히 넘어간다
    }

    @Test
    void 폴더나_확장자에_경로를_넣으면_거절한다() {
        LocalFileStorage storage = storage(base.resolve("uploads"));
        assertThatThrownBy(() -> storage.store("../covers", "png", new byte[]{1}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.store("covers", "png/../../x", new byte[]{1}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 이_저장소가_만든_주소_모양이_아니면_지우지_않는다() throws IOException {
        Path root = base.resolve("uploads");
        LocalFileStorage storage = storage(root);
        Path outside = Files.writeString(base.resolve("keep.txt"), "x");
        Path inside = Files.createDirectories(root.resolve("covers")).resolve("keep.png");
        Files.writeString(inside, "x");

        storage.delete("/files/../keep.txt");
        storage.delete("/files/covers/../../keep.txt");
        storage.delete("/files/covers/keep.png");
        storage.delete("https://example.com/cover.jpg");
        storage.delete(null);

        assertThat(outside).exists();
        assertThat(inside).exists();
    }

    private static LocalFileStorage storage(Path root) {
        return new LocalFileStorage(new UploadProperties(root.toString(), null));
    }
}

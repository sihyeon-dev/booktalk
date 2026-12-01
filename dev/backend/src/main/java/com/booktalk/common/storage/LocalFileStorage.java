package com.booktalk.common.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 서버 폴더(booktalk.upload.dir, 기본 uploads/)에 저장하는 FileStorage. 파일은 {@code /files/**}로 제공한다
 * (FileStorageWebConfig). 이름은 UUID + 확장자라 사용자 파일 이름이 경로에 들어가지 않는다.
 *
 * <p>경로 조작 방어: 폴더·확장자·지울 주소를 정해진 모양(정규식)으로만 받고, 합친 경로를 정규화한 뒤
 * 저장 폴더 밖이면 거절한다.
 */
@Slf4j
@Component
public class LocalFileStorage implements FileStorage {

    /** 화면에서 쓰는 주소의 앞부분. 정적 리소스 경로(FileStorageWebConfig)와 같아야 한다. */
    public static final String URL_PREFIX = "/files/";

    private static final Pattern DIRECTORY = Pattern.compile("[a-z]{1,30}");
    private static final Pattern EXTENSION = Pattern.compile("[a-z0-9]{1,5}");
    /** store가 만드는 상대 경로: 폴더/UUID.확장자 */
    private static final Pattern STORED_PATH = Pattern.compile(
            "[a-z]{1,30}/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.[a-z0-9]{1,5}");

    private final Path root;

    public LocalFileStorage(UploadProperties properties) {
        this.root = Path.of(properties.dir()).toAbsolutePath().normalize();
    }

    /** 저장 폴더(절대 경로). 정적 리소스 등록에 쓴다. */
    public Path root() {
        return root;
    }

    @Override
    public String store(String directory, String extension, byte[] content) {
        if (!DIRECTORY.matcher(directory).matches() || !EXTENSION.matcher(extension).matches()) {
            throw new IllegalArgumentException("저장 폴더·확장자 모양이 아닙니다: " + directory + ", " + extension);
        }
        String relative = directory + "/" + UUID.randomUUID() + "." + extension;
        Path target = resolveInside(relative);
        try {
            Files.createDirectories(target.getParent());
            // CREATE_NEW: 같은 이름이 있으면 덮어쓰지 않고 실패한다(UUID라 사실상 겹치지 않음).
            Files.write(target, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new IllegalStateException("업로드 파일을 저장하지 못했습니다: " + relative, e);
        }
        return URL_PREFIX + relative;
    }

    @Override
    public void delete(String url) {
        if (url == null || !url.startsWith(URL_PREFIX)) {
            return;
        }
        String relative = url.substring(URL_PREFIX.length());
        if (!STORED_PATH.matcher(relative).matches()) {
            log.warn("이 저장소의 주소 모양이 아니라 지우지 않음 url={}", url);
            return;
        }
        try {
            Files.deleteIfExists(resolveInside(relative));
        } catch (IOException | IllegalArgumentException e) {
            log.warn("업로드 파일을 지우지 못함 url={}", url, e);
        }
    }

    private Path resolveInside(String relative) {
        Path path = root.resolve(relative).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("저장 폴더 밖의 경로입니다: " + relative);
        }
        return path;
    }
}

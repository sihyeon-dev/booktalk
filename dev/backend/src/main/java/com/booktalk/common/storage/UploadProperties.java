package com.booktalk.common.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/**
 * booktalk.upload.* 설정 (dev-setup.md 3장).
 *
 * @param dir          LocalFileStorage가 쓰는 폴더. 상대 경로면 서버 실행 위치(dev/backend) 기준
 * @param coverMaxSize 서재 표지 한 장의 최대 크기(api-spec.md 5.1, 기본 2MB)
 */
@ConfigurationProperties("booktalk.upload")
public record UploadProperties(String dir, DataSize coverMaxSize) {

    public UploadProperties {
        if (dir == null || dir.isBlank()) {
            dir = "uploads";
        }
        if (coverMaxSize == null) {
            coverMaxSize = DataSize.ofMegabytes(2);
        }
    }
}

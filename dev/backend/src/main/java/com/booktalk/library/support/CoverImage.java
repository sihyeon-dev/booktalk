package com.booktalk.library.support;

import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

/**
 * 서재 표지로 올린 이미지 한 장을 검사한 결과 (api-spec.md 5.1: jpg·png·webp, 2MB 이하).
 *
 * <p>확장자, Content-Type, 파일 앞부분(매직 바이트) 세 가지가 모두 같은 형식이어야 받는다. 앞의 둘은 보내는 쪽이
 * 마음대로 붙일 수 있어서, 이름만 .png로 바꾼 다른 파일(위장 파일)은 매직 바이트에서 걸린다. 저장할 때 확장자는
 * 사용자의 파일 이름이 아니라 확인한 형식의 것을 쓴다.
 */
public record CoverImage(Type type, byte[] content) {

    /** 받는 형식. 매직 바이트는 각 형식 명세의 파일 머리(시그니처)다. */
    public enum Type {
        JPEG("jpg", "image/jpeg", new String[]{"jpg", "jpeg"}),
        PNG("png", "image/png", new String[]{"png"}),
        WEBP("webp", "image/webp", new String[]{"webp"});

        private final String extension;
        private final String contentType;
        private final String[] fileExtensions;

        Type(String extension, String contentType, String[] fileExtensions) {
            this.extension = extension;
            this.contentType = contentType;
            this.fileExtensions = fileExtensions;
        }

        public String extension() {
            return extension;
        }

        static Optional<Type> ofFileName(String fileName) {
            if (fileName == null) {
                return Optional.empty();
            }
            int dot = fileName.lastIndexOf('.');
            String ext = dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
            return Arrays.stream(values()).filter(t -> Arrays.asList(t.fileExtensions).contains(ext)).findFirst();
        }

        static Optional<Type> ofContentType(String contentType) {
            if (contentType == null) {
                return Optional.empty();
            }
            try {
                MediaType mediaType = MediaType.parseMediaType(contentType);
                String value = (mediaType.getType() + "/" + mediaType.getSubtype()).toLowerCase(Locale.ROOT);
                return Arrays.stream(values()).filter(t -> t.contentType.equals(value)).findFirst();
            } catch (InvalidMediaTypeException e) {
                return Optional.empty();
            }
        }

        /** 파일 앞부분으로 실제 형식을 알아낸다. JPEG FF D8 FF, PNG 89 'PNG' 0D 0A 1A 0A, WebP 'RIFF' ? ? ? ? 'WEBP' */
        static Optional<Type> ofContent(byte[] b) {
            if (startsWith(b, 0, 0xFF, 0xD8, 0xFF)) {
                return Optional.of(JPEG);
            }
            if (startsWith(b, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
                return Optional.of(PNG);
            }
            if (startsWith(b, 0, 'R', 'I', 'F', 'F') && startsWith(b, 8, 'W', 'E', 'B', 'P')) {
                return Optional.of(WEBP);
            }
            return Optional.empty();
        }

        private static boolean startsWith(byte[] b, int offset, int... signature) {
            if (b.length < offset + signature.length) {
                return false;
            }
            for (int i = 0; i < signature.length; i++) {
                if ((b[offset + i] & 0xFF) != signature[i]) {
                    return false;
                }
            }
            return true;
        }
    }

    /**
     * 파일이 없거나 비면 400 INVALID_INPUT, 최대 크기를 넘으면 400 FILE_TOO_LARGE,
     * 형식이 jpg·png·webp가 아니거나 확장자·Content-Type·내용이 서로 다르면 400 INVALID_FILE_TYPE.
     */
    public static CoverImage of(MultipartFile file, DataSize maxSize) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "표지로 쓸 이미지 파일을 골라 주세요.");
        }
        if (file.getSize() > maxSize.toBytes()) {
            throw new BusinessException(ErrorCode.FILE_TOO_LARGE,
                    "표지 이미지는 " + maxSize.toMegabytes() + "MB 이하만 올릴 수 있습니다.");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw new IllegalStateException("업로드 파일을 읽지 못했습니다.", e);
        }
        Optional<Type> byName = Type.ofFileName(file.getOriginalFilename());
        Optional<Type> byContentType = Type.ofContentType(file.getContentType());
        Optional<Type> byContent = Type.ofContent(content);
        if (byContent.isEmpty() || !byContent.equals(byName) || !byContent.equals(byContentType)) {
            throw new BusinessException(ErrorCode.INVALID_FILE_TYPE);
        }
        return new CoverImage(byContent.get(), content);
    }
}

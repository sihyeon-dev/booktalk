package com.booktalk.common.storage;

/**
 * 업로드 파일 저장소 (prd.md 4.4, architecture.md 6장). 개발·시연은 LocalFileStorage(서버 폴더),
 * 배포 저장소가 정해지면 S3 등 다른 구현으로 바꾼다. 서비스는 이 인터페이스와 돌려받은 주소만 안다.
 *
 * <p>파일 이름은 저장소가 정한다(사용자가 보낸 파일 이름은 쓰지 않음). 형식·크기 검사는 부르는 쪽의 일이다.
 */
public interface FileStorage {

    /**
     * directory 아래에 새 이름으로 저장하고, 화면에서 그대로 쓸 주소를 돌려준다(로컬은 {@code /files/covers/<uuid>.png}).
     *
     * @param directory 저장소 안의 폴더 이름(영문 소문자, 예: covers). 코드가 정한 값만 넘긴다.
     * @param extension 확장자(영문 소문자·숫자, 점 없이). 부르는 쪽이 파일 내용으로 확인한 형식의 확장자.
     * @throws IllegalStateException 저장하지 못함(디스크 오류 등) → 500
     */
    String store(String directory, String extension, byte[] content);

    /**
     * store가 돌려준 주소의 파일을 지운다. null이거나 이 저장소가 만든 주소 모양이 아니면(카카오 표지 등)
     * 아무것도 하지 않는다. 지우지 못해도 예외를 던지지 않고 로그만 남긴다(화면 동작에는 영향이 없음).
     */
    void delete(String url);
}

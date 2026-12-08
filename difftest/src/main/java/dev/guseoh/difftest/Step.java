package dev.guseoh.difftest;

/** 두 대상에 똑같이 보내는 요청 하나. {@code body}가 없으면 {@code null}. */
public record Step(String title, String method, String path, String body) {

    static Step get(String title, String path) {
        return new Step(title, "GET", path, null);
    }

    static Step post(String title, String path, String body) {
        return new Step(title, "POST", path, body);
    }
}

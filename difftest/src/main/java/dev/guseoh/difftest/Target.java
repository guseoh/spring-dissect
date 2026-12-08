package dev.guseoh.difftest;

/** 비교 대상 하나: HTTP 주소와 그 대상이 쓰는 DB. */
public record Target(String name, String baseUrl, String jdbcUrl, String username, String password) {
}

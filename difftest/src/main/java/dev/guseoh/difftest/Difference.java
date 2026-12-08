package dev.guseoh.difftest;

/** 처음 갈라진 지점과 양쪽의 값. */
public record Difference(String where, String baseline, String candidate) {
}

package dev.guseoh.difftest;

import tools.jackson.databind.JsonNode;

public record Response(int status, String mediaType, String location, JsonNode body) {
}

package com.evcharger.backend.dto;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
//default jackson 3 parser reject format without seconds
public class ApiInstantDeserializer extends ValueDeserializer<Instant> {
    @Override
    public Instant deserialize(JsonParser p, DeserializationContext ctxt) {
        return Instant.from(DateTimeFormatter.ISO_OFFSET_DATE_TIME.parse(p.getString()));
    }
}
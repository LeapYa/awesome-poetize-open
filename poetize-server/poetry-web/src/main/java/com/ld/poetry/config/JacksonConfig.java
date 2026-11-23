package com.ld.poetry.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;
import tools.jackson.databind.module.SimpleModule;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Jackson 配置。
 *
 * <p>接口中 {@code LocalDateTime} 字段普遍使用 {@code @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")}，
 * 只接受空格分隔的格式；而浏览器日期选择器序列化 Date 后得到的是 ISO 8601（如
 * {@code 2026-11-23T10:42:03.000Z}），会导致请求体解析失败。这里统一放宽反序列化，
 * 同时兼容前端格式化字符串、ISO 本地时间与带时区的 ISO 时间。</p>
 */
@Configuration
public class JacksonConfig {

    private static final DateTimeFormatter SPACE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 与实体 @JsonFormat 的 timezone = "GMT+8" 保持一致
     */
    private static final ZoneOffset DEFAULT_ZONE_OFFSET = ZoneOffset.ofHours(8);

    @Bean
    public JsonMapperBuilderCustomizer lenientLocalDateTimeCustomizer() {
        return builder -> builder.addModule(new SimpleModule("lenientLocalDateTime")
                .addDeserializer(LocalDateTime.class, new LenientLocalDateTimeDeserializer()));
    }

    /**
     * 宽松的 LocalDateTime 反序列化器，接受：
     * <ul>
     *     <li>2026-11-23 18:42:03</li>
     *     <li>2026-11-23T18:42:03 / 2026-11-23T18:42:03.123</li>
     *     <li>2026-11-23T18:42:03+08:00</li>
     *     <li>2026-11-23T10:42:03.000Z（按 GMT+8 转为 18:42:03）</li>
     * </ul>
     * 空字符串按 null 处理，交由业务层决定默认值。
     */
    static class LenientLocalDateTimeDeserializer extends ValueDeserializer<LocalDateTime> {

        @Override
        public LocalDateTime deserialize(JsonParser parser, DeserializationContext context) {
            // 非字符串（数组、时间戳等）保持 Jackson 原生行为
            if (!parser.hasToken(JsonToken.VALUE_STRING)) {
                return LocalDateTimeDeserializer.INSTANCE.deserialize(parser, context);
            }

            String text = parser.getValueAsString();
            if (text == null || text.isBlank()) {
                return null;
            }
            text = text.trim();

            try {
                return LocalDateTime.parse(text, SPACE_FORMATTER);
            } catch (DateTimeParseException ignored) {
                // 继续尝试 ISO 8601
            }

            try {
                return LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            } catch (DateTimeParseException ignored) {
                // 继续尝试带时区偏移
            }

            try {
                return OffsetDateTime.parse(text, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                        .atZoneSameInstant(DEFAULT_ZONE_OFFSET)
                        .toLocalDateTime();
            } catch (DateTimeParseException e) {
                throw context.weirdStringException(text, LocalDateTime.class,
                        "时间格式不合法，应为 yyyy-MM-dd HH:mm:ss 或 ISO 8601");
            }
        }
    }
}

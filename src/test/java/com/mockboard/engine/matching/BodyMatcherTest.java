package com.mockboard.engine.matching;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.Option;
import com.jayway.jsonpath.spi.json.Jackson3JsonProvider;
import com.jayway.jsonpath.spi.json.JsonProvider;
import com.jayway.jsonpath.spi.mapper.Jackson3MappingProvider;
import com.jayway.jsonpath.spi.mapper.MappingProvider;
import com.mockboard.dispatch.RequestBodyReader;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.EnumSet;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class BodyMatcherTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @BeforeAll
    static void configureJsonPath() {
        Configuration.setDefaults(new Configuration.Defaults() {
            private final JsonProvider jsonProvider = new Jackson3JsonProvider();
            private final MappingProvider mappingProvider = new Jackson3MappingProvider();

            @Override
            public JsonProvider jsonProvider() {
                return jsonProvider;
            }

            @Override
            public MappingProvider mappingProvider() {
                return mappingProvider;
            }

            @Override
            public Set<Option> options() {
                return EnumSet.noneOf(Option.class);
            }
        });
    }

    @Test
    void nullRuleMatches() {
        var snapshot = snapshot("{}", "application/json");
        assertThat(BodyMatcher.matches(null, snapshot, MAPPER)).isTrue();
    }

    @Test
    void jsonEqualIgnoresKeyOrder() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{\"b\":2,\"a\":1}", JsonSemanticMode.EQUAL, null);
        var snapshot = snapshot("{\"a\":1,\"b\":2}", "application/json");
        assertThat(BodyMatcher.matches(rule, snapshot, MAPPER)).isTrue();
    }

    @Test
    void jsonEqualArrayOrderSensitive() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "[1,2]", JsonSemanticMode.EQUAL, null);
        assertThat(BodyMatcher.matches(rule, snapshot("[2,1]", "application/json"), MAPPER)).isFalse();
        assertThat(BodyMatcher.matches(rule, snapshot("[1,2]", "application/json"), MAPPER)).isTrue();
    }

    @Test
    void jsonSubsetMatchesNestedStructure() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_SUBSET, "{\"a\":1}", JsonSemanticMode.SUBSET, null);
        assertThat(BodyMatcher.matches(rule, snapshot("{\"a\":1,\"b\":2}", "application/json"), MAPPER)).isTrue();
        assertThat(BodyMatcher.matches(rule, snapshot("{\"a\":2}", "application/json"), MAPPER)).isFalse();
    }

    @Test
    void jsonPathMatch() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_PATH, "$.data.id", JsonSemanticMode.EQUAL, null);
        assertThat(BodyMatcher.matches(rule, snapshot("{\"data\":{\"id\":42}}", "application/json"), MAPPER)).isTrue();
        assertThat(BodyMatcher.matches(rule, snapshot("{\"data\":{}}", "application/json"), MAPPER)).isFalse();
    }

    @Test
    void containsAndRegex() {
        var contains = new MockConfig.BodyRule(BodyMatchType.CONTAINS, "world", JsonSemanticMode.EQUAL, null);
        assertThat(BodyMatcher.matches(contains, snapshot("hello world", "text/plain"), MAPPER)).isTrue();

        var regex = new MockConfig.BodyRule(BodyMatchType.REGEX, "^\\{.*\\}$", JsonSemanticMode.EQUAL, null);
        assertThat(BodyMatcher.matches(regex, snapshot("{\"ok\":true}", "application/json"), MAPPER, Pattern.compile("^\\{.*\\}$")))
                .isTrue();
    }

    @Test
    void nonJsonBodyWithJsonEqualReturnsFalse() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{}", JsonSemanticMode.EQUAL, null);
        assertThat(BodyMatcher.matches(rule, snapshot("not-json", "text/plain"), MAPPER)).isFalse();
    }

    @Test
    void nullSnapshotFailsJsonMatchersExceptEmptyObjectRule() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{\"a\":1}", JsonSemanticMode.EQUAL, null);
        assertThat(BodyMatcher.matches(rule, null, MAPPER)).isFalse();

        var emptyObject = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{}", JsonSemanticMode.EQUAL, null);
        assertThat(BodyMatcher.matches(emptyObject, null, MAPPER)).isTrue();
    }

    private static RequestBodyReader.BodySnapshot snapshot(String body, String contentType) {
        return new RequestBodyReader.BodySnapshot(body.getBytes(), body, contentType);
    }
}

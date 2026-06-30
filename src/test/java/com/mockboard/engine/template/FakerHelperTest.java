package com.mockboard.engine.template;

import com.mockboard.engine.template.helper.FakerHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FakerHelperTest {

    @ParameterizedTest
    @CsvSource({
        "name.fullName",
        "internet.emailAddress",
        "phone.cellPhone",
        "address.city",
        "date.birthday",
        "number.digits",
        "lorem.word",
        "uuid.v4"
    })
    void resolve_whitelistedProvider_returnsNonEmpty(String path) {
        Object value = FakerHelper.resolve(path);
        assertThat(value).isNotNull();
        assertThat(value.toString()).isNotBlank();
    }

    @Test
    void resolve_invalidProvider_throws() {
        assertThatThrownBy(() -> FakerHelper.resolve("evil.hack"))
                .isInstanceOf(TemplateRenderException.class)
                .hasMessageContaining("not allowed");
    }

    @Test
    void resolve_unknownMethod_throws() {
        assertThatThrownBy(() -> FakerHelper.resolve("name.nonExistentMethod"))
                .isInstanceOf(TemplateRenderException.class)
                .hasMessageContaining("Unknown faker method");
    }
}

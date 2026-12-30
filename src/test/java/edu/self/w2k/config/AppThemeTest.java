package edu.self.w2k.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AppThemeTest {

    @ParameterizedTest
    @EnumSource(AppTheme.class)
    void should_read_back_every_key_it_writes(AppTheme theme) {
        // When / Then
        assertThat(AppTheme.fromKey(theme.key())).contains(theme);
    }

    @Test
    void should_reject_a_key_no_theme_uses() {
        // When / Then
        assertThat(AppTheme.fromKey("nord")).isEmpty();
        assertThat(AppTheme.fromKey(null)).isEmpty();
    }

    @Test
    void should_show_the_theme_label_in_a_picker() {
        // When / Then
        assertThat(AppTheme.CUPERTINO).hasToString("AtlantaFX — Cupertino");
        assertThat(AppTheme.JAVAFX).hasToString("JavaFX");
    }
}

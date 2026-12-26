package edu.self.w2k.render;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class EntryBodyTest {

    @Test
    void should_put_neighbouring_inline_parts_on_one_line() {
        // Given
        EntryBody unit = new EntryBody();

        // When
        unit.addInline("/kat/");
        unit.addInline("");
        unit.addInline("<i>noun</i>");
        unit.addBlock("<div>An animal.</div>");

        // Then
        assertThat(unit.toHtml()).isEqualTo("<div>/kat/ <i>noun</i></div><div>An animal.</div>");
    }

    @Test
    void should_split_inline_parts_when_a_blank_line_or_a_block_comes_between() {
        // Given
        EntryBody unit = new EntryBody();

        // When
        unit.addInline("<i>noun</i>");
        unit.addBlankLine();
        unit.addInline("/kat/");
        unit.addBlock("<div>An animal.</div>");
        unit.addInline("last");

        // Then
        assertThat(unit.toHtml()).isEqualTo("<div><i>noun</i></div><div>&#160;</div><div>/kat/</div>"
                + "<div>An animal.</div><div>last</div>");
    }

    @Test
    void should_write_one_blank_line_when_the_part_between_two_is_empty() {
        // Given
        EntryBody unit = new EntryBody();

        // When
        unit.addBlock("<div>An animal.</div>");
        unit.addBlankLine();
        unit.addBlock("");
        unit.addBlankLine();
        unit.addBlock("<div>≈ feline</div>");

        // Then
        assertThat(unit.toHtml()).isEqualTo("<div>An animal.</div><div>&#160;</div><div>≈ feline</div>");
    }

    @Test
    void should_write_no_blank_line_when_nothing_is_above_or_below_it() {
        // Given
        EntryBody unit = new EntryBody();

        // When
        unit.addBlankLine();
        unit.addBlock("<div>An animal.</div>");
        unit.addBlankLine();
        unit.addBlock("");

        // Then
        assertThat(unit.toHtml()).isEqualTo("<div>An animal.</div>");
    }
}

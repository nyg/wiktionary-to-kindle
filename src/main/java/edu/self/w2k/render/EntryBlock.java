package edu.self.w2k.render;

import java.util.List;

/** A piece of a rendered entry, for a preview that draws it as text: a line, or a list item with blocks of its own. */
public sealed interface EntryBlock {

    record Run(String text, boolean italic, boolean bold) {}

    record Line(List<Run> runs) implements EntryBlock {}

    record Item(String marker, List<EntryBlock> blocks) implements EntryBlock {}
}

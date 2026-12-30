package edu.self.w2k.render;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.model.WiktionaryEntry;
import edu.self.w2k.model.WiktionaryExample;
import edu.self.w2k.model.WiktionaryForm;
import edu.self.w2k.model.WiktionaryLinkage;
import edu.self.w2k.model.WiktionarySense;
import edu.self.w2k.model.WiktionarySound;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * The entry both desktop apps preview a layout on. It goes through the dictionary renderer, so a
 * preview cannot drift from the real thing, and its HTML is broken down into {@link EntryBlock}s
 * because a web view is a lot of machinery for the handful of tags an entry uses.
 */
public final class SampleEntry {

    private static final WiktionaryEntry ENTRY = new WiktionaryEntry("lantern", "en", "noun",
            List.of(new WiktionarySense(List.of("A portable light in a protective case."),
                                        List.of(new WiktionaryExample("She hung the lantern by the door.",
                                                                      null, null, List.of(List.of(13, 20)))),
                                        List.of()),
                    new WiktionarySense(List.of("A structure on a roof that lets in light."), List.of(), List.of())
                            .withRawGlosses(List.of("(architecture) A structure on a roof that lets in light."))),
            List.of(new WiktionaryForm("lanterns", List.of("plural"), null, null)))
            .withSounds(List.of(new WiktionarySound("/ˈlæn.tən/")))
            .withEtymologyText("From Middle English lanterne, from Old French lanterne.")
            .withSynonyms(List.of(new WiktionaryLinkage("lamp"), new WiktionaryLinkage("light")));

    private static final String EDITION = "en";
    private static final String BULLET = "•";

    private SampleEntry() {}

    /** The headword, then the entry as {@code layout} arranges it. */
    public static List<EntryBlock> preview(EntryLayout layout) {
        String html = new HtmlDefinitionRenderer(EDITION, layout).render(ENTRY)
                                                                 .map(RenderedEntry::html)
                                                                 .orElseThrow();
        List<EntryBlock> blocks = new ArrayList<>();
        blocks.add(new EntryBlock.Line(List.of(new EntryBlock.Run(ENTRY.word(), false, true))));
        appendBlocks(blocks, parse(html), false, false);
        return blocks;
    }

    private static Element parse(String html) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newDefaultInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return factory.newDocumentBuilder()
                          .parse(new InputSource(new StringReader("<entry>" + html + "</entry>")))
                          .getDocumentElement();
        }
        catch (ParserConfigurationException | SAXException | IOException e) {
            throw new IllegalStateException("The renderer produced an entry that is not well-formed", e);
        }
    }

    /** Adds the children of {@code parent} to {@code blocks}, one line per run of inline ones. */
    private static void appendBlocks(List<EntryBlock> blocks, Node parent, boolean italic, boolean bold) {
        List<EntryBlock.Run> line = null;
        int item = 0;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            switch (node.getNodeName()) {
                case "div", "ul", "ol" -> {
                    line = null;
                    appendBlocks(blocks, node, italic, bold);
                }
                case "li" -> blocks.add(listItem(node, "ol".equals(parent.getNodeName()) ? ++item + "." : BULLET));
                default -> {
                    if (line == null) {
                        line = new ArrayList<>();
                        blocks.add(new EntryBlock.Line(line));
                    }
                    appendInline(line, node, italic, bold);
                }
            }
        }
    }

    private static EntryBlock listItem(Node item, String marker) {
        List<EntryBlock> content = new ArrayList<>();
        appendBlocks(content, item, false, false);
        return new EntryBlock.Item(marker, content);
    }

    private static void appendInline(List<EntryBlock.Run> line, Node node, boolean italic, boolean bold) {
        if (node.getNodeType() == Node.TEXT_NODE) {
            line.add(new EntryBlock.Run(node.getNodeValue(), italic, bold));
            return;
        }
        if ("br".equals(node.getNodeName())) {
            line.add(new EntryBlock.Run("\n", italic, bold));
            return;
        }
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
            appendInline(line, child, italic || "i".equals(node.getNodeName()), bold || "b".equals(node.getNodeName()));
        }
    }
}

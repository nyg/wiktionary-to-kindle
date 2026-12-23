package edu.self.w2k.gui;

import java.io.IOException;
import java.io.StringReader;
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
import edu.self.w2k.render.HtmlDefinitionRenderer;
import edu.self.w2k.render.RenderedEntry;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * A sample entry as a Kindle shows it. It displays the HTML the dictionary renderer produces, so the
 * preview cannot drift from the real thing; a WebView would add its whole module to the bundle for
 * the handful of tags an entry uses.
 */
final class EntryPreview extends VBox {

    static final WiktionaryEntry SAMPLE = new WiktionaryEntry("lantern", "en", "noun",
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

    private static final String SAMPLE_EDITION = "en";
    private static final String BULLET = "•";

    EntryPreview() {
        getStyleClass().add("entry-preview");
    }

    void show(EntryLayout layout) {
        String html = new HtmlDefinitionRenderer(SAMPLE_EDITION, layout).render(SAMPLE)
                                                                        .map(RenderedEntry::html)
                                                                        .orElseThrow();
        Text headword = text(SAMPLE.word(), false, true);
        getChildren().setAll(new TextFlow(headword));
        appendBlocks(this, parse(html), false, false);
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

    /** Fills {@code box} with the children of {@code parent}, one line of text per run of inline ones. */
    private static void appendBlocks(VBox box, Node parent, boolean italic, boolean bold) {
        TextFlow line = null;
        int item = 0;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            switch (node.getNodeName()) {
                case "div", "ul", "ol" -> {
                    line = null;
                    appendBlocks(box, node, italic, bold);
                }
                case "li" -> box.getChildren().add(
                        listItem(node, "ol".equals(parent.getNodeName()) ? ++item + "." : BULLET));
                default -> {
                    if (line == null) {
                        line = new TextFlow();
                        box.getChildren().add(line);
                    }
                    appendInline(line, node, italic, bold);
                }
            }
        }
    }

    private static HBox listItem(Node item, String marker) {
        VBox content = new VBox();
        HBox.setHgrow(content, Priority.ALWAYS);
        appendBlocks(content, item, false, false);
        HBox row = new HBox(text(marker, false, false), content);
        row.getStyleClass().add("entry-list-item");
        return row;
    }

    private static void appendInline(TextFlow line, Node node, boolean italic, boolean bold) {
        if (node.getNodeType() == Node.TEXT_NODE) {
            line.getChildren().add(text(node.getNodeValue(), italic, bold));
            return;
        }
        if ("br".equals(node.getNodeName())) {
            line.getChildren().add(text("\n", italic, bold));
            return;
        }
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
            appendInline(line, child, italic || "i".equals(node.getNodeName()), bold || "b".equals(node.getNodeName()));
        }
    }

    private static Text text(String content, boolean italic, boolean bold) {
        Text text = new Text(content);
        text.getStyleClass().add("entry-text");
        if (italic) {
            text.getStyleClass().add("italic");
        }
        if (bold) {
            text.getStyleClass().add("bold");
        }
        return text;
    }
}

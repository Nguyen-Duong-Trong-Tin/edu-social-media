package com.eduSocialMedia.utils;

import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Image;
import org.commonmark.node.Link;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

public final class MarkdownUtil {
  private static final Parser PARSER = Parser.builder().build();
  private static final HtmlRenderer RENDERER = HtmlRenderer.builder().escapeHtml(true).build();

  private MarkdownUtil() {
  }

  /**
   * HTML for a mail, safe for text nobody has checked: HTML in it is escaped, and only the text is left of links and
   * pictures.
   */
  public static String toMailHtml(String markdown) {
    // Mail programs do not show checkboxes
    Node document = PARSER.parse(markdown
        .replaceAll("(?m)^(\\s*[-*+] )\\[ \\] ", "$1☐ ")
        .replaceAll("(?m)^(\\s*[-*+] )\\[[xX]\\] ", "$1☑ "));
    document.accept(new AbstractVisitor() {
      @Override
      public void visit(Link link) {
        visitChildren(link);
        unwrap(link);
      }

      @Override
      public void visit(Image image) {
        visitChildren(image);
        unwrap(image);
      }
    });
    return RENDERER.render(document);
  }

  private static void unwrap(Node node) {
    while (node.getFirstChild() != null) {
      node.insertBefore(node.getFirstChild());
    }
    node.unlink();
  }
}

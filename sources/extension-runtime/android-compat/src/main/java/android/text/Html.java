package android.text;


import android.graphics.drawable.Drawable;
import java.util.Set;
import org.jetbrains.annotations.NotNull;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeVisitor;
import org.xml.sax.XMLReader;

/**
 * Project: TachiServer
 * Author: nulldev
 * Creation Date: 16/08/16
 *
 * Android compat class for processing HTML
 */

public class Html {

    public static final int FROM_HTML_MODE_LEGACY = 0x00000000;

    private static final Set<String> PARAGRAPHS =
            Set.of("p", "ul", "li", "div", "blockquote", "h1", "h2", "h3", "h4", "h5", "h6");

    public static Spanned fromHtml(String source) {
        return fromHtml(source, FROM_HTML_MODE_LEGACY);
    }

    public static Spanned fromHtml(String source, int flags) {
        StringBuilder text = new StringBuilder();
        Jsoup.parseBodyFragment(source).body().traverse(new NodeVisitor() {
            @Override
            public void head(@NotNull Node node, int depth) {
                if (node instanceof TextNode) {
                    appendCollapsed(text, ((TextNode) node).getWholeText());
                } else if (isParagraph(node)) {
                    startParagraph(text);
                }
            }

            @Override
            public void tail(@NotNull Node node, int depth) {
                if (node.nameIs("br")) {
                    text.append('\n');
                } else if (isParagraph(node)) {
                    startParagraph(text);
                }
            }
        });
        return new SpannableString(text);
    }

    private static boolean isParagraph(Node node) {
        return PARAGRAPHS.contains(node.nodeName());
    }

    // A blank line sets a paragraph apart, unless one is there or it is the first
    private static void startParagraph(StringBuilder text) {
        if (text.length() == 0) return;
        while (text.length() < 2 || text.charAt(text.length() - 1) != '\n' || text.charAt(text.length() - 2) != '\n') {
            text.append('\n');
        }
    }

    private static void appendCollapsed(StringBuilder text, String characters) {
        for (int i = 0; i < characters.length(); i++) {
            char c = characters.charAt(i);
            if (!isCollapsible(c)) {
                text.append(c);
            } else if (text.length() > 0 && !isCollapsible(text.charAt(text.length() - 1))) {
                text.append(' ');
            }
        }
    }

    private static boolean isCollapsible(char c) {
        return c == ' ' || c == '\n';
    }

    public static Spanned fromHtml(String source, Html.ImageGetter imageGetter, Html.TagHandler tagHandler) {
        throw new RuntimeException("Stub!");
    }

    public static String toHtml(Spanned text) {
        return text.toString();
    }

    /** From: http://stackoverflow.com/a/25228492/5054192 **/
    public static String escapeHtml(CharSequence s) {
        StringBuilder out = new StringBuilder(Math.max(16, s.length()));
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c > 127 || c == '"' || c == '<' || c == '>' || c == '&') {
                out.append("&#");
                out.append((int) c);
                out.append(';');
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    public interface TagHandler {
        void handleTag(boolean var1, String var2, Editable var3, XMLReader var4);
    }

    public interface ImageGetter {
        Drawable getDrawable(String var1);
    }
}

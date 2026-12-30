package app.katari.entry.interactions.book.format.html.prosechapter.css

/**
 * The styles elements have before the book styles them, as a browser's own style sheet gives them, so a book undoes
 * them the way it does in a browser: `font-weight: normal` on a `<b>` is plain text.
 *
 * Headings keep the reader's sizes, which suit a phone better than a browser's, with margins as wide as a browser's
 * at those sizes. Lists and definitions sit less deep than a browser's for the same reason, and figures not at all.
 */
internal const val BROWSER_STYLES = """
    [hidden]:not([hidden="until-found"]), template, datalist, dialog:not([open]) { display: none }
    b, strong { font-weight: bolder }
    i, em, cite, dfn, var, address { font-style: italic }
    u, ins { text-decoration: underline }
    s, strike, del { text-decoration: line-through }
    small { font-size: smaller }
    big { font-size: larger }
    sub { font-size: smaller; vertical-align: sub }
    sup { font-size: smaller; vertical-align: super }
    code, kbd, samp, tt, pre { font-family: monospace }
    pre { white-space: pre }
    mark { background-color: #ff0; color: #000 }
    center { text-align: center }
    q::before { content: open-quote }
    q::after { content: close-quote }
    p, pre, ul, ol, dl, blockquote, figure { margin: 1em 0 }
    ul, ol { padding-left: 2em }
    ul { list-style-type: disc }
    ol { list-style-type: decimal }
    ul ul, ol ul { list-style-type: circle }
    ul ul ul, ul ol ul, ol ul ul, ol ol ul { list-style-type: square }
    ul ul, ul ol, ol ul, ol ol { margin: 0; padding-left: 1.5em }
    dd { margin-left: 2em }
    h1, h2, h3, h4, h5, h6 { font-weight: bold }
    h1 { font-size: 1.5em; margin: 0.893em 0 }
    h2 { font-size: 1.4em; margin: 0.889em 0 }
    h3 { font-size: 1.3em; margin: 0.9em 0 }
    h4 { font-size: 1.2em; margin: 1.108em 0 }
    h5 { font-size: 1.1em; margin: 1.26em 0 }
    h6 { font-size: 1em; margin: 1.561em 0 }
    hr { margin: 0.5em auto }
    caption { text-align: center }
    th { font-weight: bold; text-align: center }
    td, th { padding: 0.5em }
    thead, tbody, tfoot { vertical-align: middle }
    tr, td, th { vertical-align: inherit }
"""

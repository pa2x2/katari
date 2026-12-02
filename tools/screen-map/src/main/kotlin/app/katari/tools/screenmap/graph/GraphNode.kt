package app.katari.tools.screenmap.graph

import app.katari.tools.screenmap.source.SourceFile

/** Something the code graph links: a declaration, or the place a kit container opens. Compared by identity. */
internal interface GraphNode {
    val file: SourceFile
}

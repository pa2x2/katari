package app.katari.entry.interactions.book.preparation

import dev.icerock.moko.resources.StringResource

/** The book's own nature keeps it from being read here, however often it is opened. [explanation] tells the reader why. */
internal class BookRefusedException(val explanation: StringResource) : Exception()

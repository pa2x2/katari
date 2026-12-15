package app.katari.image.enhancement.spi.server

/** Thrown by a step whose server didn't answer, which hosts tell apart from a server that failed the image. */
class ImageEnhancementServerUnreachable(cause: Throwable) : Exception("The server didn't answer", cause)

package app.katari.model.builder

/** The upstream files hold something the builder doesn't read or can't express in ncnn. */
internal class UnsupportedModelException(message: String) : Exception(message)

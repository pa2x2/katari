package eu.kanade.domain.source.interactor

import tachiyomi.domain.source.model.Source

fun Source.nameMatches(query: String): Boolean = name.contains(query.trim(), ignoreCase = true)

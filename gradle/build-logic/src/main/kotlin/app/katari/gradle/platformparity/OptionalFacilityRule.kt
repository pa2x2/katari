package app.katari.gradle.platformparity

/*
 * B6. A platform that lacks what an `@OptionalPlatformFacility` stands for leaves it unbound, and the graph compiles all
 * the same, so the compiler no longer tells a platform without it from one whose answer got lost. Two ways of losing it
 * are reported: a binding of the plain type, which nothing asks for, as shared code asks for the nullable one, and a
 * facility that no platform binds.
 */

internal fun optionalFacilityFindings(codebase: PlatformCodebase): List<PlatformFinding> {
    val answers = codebase.files
        .filter { it.platform != null && it.sourceSet.module.path in codebase.appModules }
        .flatMap(codebase::optionalFacilityAnswers)
    val unusable = answers.filterNot { it.nullable }.map { answer ->
        PlatformFinding(
            relativePath = answer.file.relativePath,
            lineNumber = answer.file.lineNumberAt(answer.offset),
            reason = "nothing reads this answer to the @OptionalPlatformFacility ${answer.facility}; bind it as " +
                "nullable, ${answer.facility.substringAfterLast('.')}?",
        )
    }
    val answered = answers.mapTo(mutableSetOf()) { it.facility }
    val unanswered = (codebase.optionalFacilities - answered).map { facility ->
        val (file, type) = codebase.types.getValue(facility).first { (file, _) -> file.platform == null }
        PlatformFinding(
            relativePath = file.relativePath,
            lineNumber = file.lineNumberAt(type.offset),
            reason = "no platform binds the @OptionalPlatformFacility $facility, so what the app offers through it " +
                "never shows",
        )
    }
    return unusable + unanswered
}

private class OptionalFacilityAnswer(
    val file: PlatformFile,
    val offset: Int,
    val facility: String,
    val nullable: Boolean,
)

private fun PlatformCodebase.optionalFacilityAnswers(file: PlatformFile): List<OptionalFacilityAnswer> {
    fun facilities(names: List<String>) =
        names.flatMap(file::candidates).filter { it in optionalFacilities }.distinct()
    val contributed = file.types
        .filter { "ContributesBinding" in it.annotations }
        .flatMap { type ->
            facilities(type.superTypes).map { OptionalFacilityAnswer(file, type.offset, it, nullable = false) }
        }
    val bound = file.bindings.filter(BindingDeclaration::bindsAlone).flatMap { binding ->
        facilities(binding.boundTypes).map {
            OptionalFacilityAnswer(file, binding.offset, it, nullable = binding.bindsNullable)
        }
    }
    return contributed + bound
}

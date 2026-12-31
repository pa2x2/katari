package app.katari.gradle.extensions

import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestLogEvent
import org.gradle.kotlin.dsl.withType

fun Project.configureTest() {
    tasks.withType<Test> {
        useJUnitPlatform()
        testLogging {
            events(TestLogEvent.PASSED, TestLogEvent.SKIPPED, TestLogEvent.FAILED)
        }
        // mockk's inline mocking needs byte-buddy's agent and appends its dispatcher to the boot class path.
        // Attached at startup, the agent is reused instead of being attached to the running JVM, which JDK 21
        // warns about and later JDKs refuse. Class-data sharing is off because that boot class path append
        // leaves it covering only the JDK's own classes.
        doFirst {
            this as Test
            classpath.find { it.name.startsWith("byte-buddy-agent-") }
                ?.let { jvmArgs("-javaagent:${it.absolutePath}", "-Xshare:off") }
        }
    }
}

import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

// The task checkLicences, for the applications: every library that is shipped has a licence that suits MIT and is in
// notices/licences.txt, which the applications show. Another licence needs its text there first. The name of
// the configuration that has them is in the extra property licencesOf.
val shipped = extra["licencesOf"] as String
val allowed = listOf("apache")

val factory: DocumentBuilderFactory =
    DocumentBuilderFactory.newInstance().apply { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }

fun Element.child(name: String): Element? = (0 until childNodes.length).map(childNodes::item).filterIsInstance<Element>().find { it.tagName == name }

/** The licences that the POM of a library names, or else those of its parent. */
fun licences(library: String): List<String> {
    val pom =
        configurations.detachedConfiguration(dependencies.create("$library@pom")).run {
            isTransitive = false
            factory.newDocumentBuilder().parse(singleFile).documentElement
        }
    val names = pom.child("licenses")?.getElementsByTagName("name")
    if (names != null && names.length > 0) return (0 until names.length).map { names.item(it).textContent.trim() }
    val parent = pom.child("parent") ?: return emptyList()
    return licences(listOf("groupId", "artifactId", "version").joinToString(":") { parent.child(it)!!.textContent.trim() })
}

tasks.register("checkLicences") {
    group = "verification"
    description = "Checks that the libraries of the application have licences that suit MIT."
    notCompatibleWithConfigurationCache("Reads the POM files while it runs")
    doLast {
        val libraries =
            configurations
                .getByName(shipped)
                .incoming.resolutionResult.allComponents
                .mapNotNull { it.id as? ModuleComponentIdentifier }
                .map { "${it.group}:${it.module}:${it.version}" }
                .distinct()
                .sorted()
                .associateWith(::licences)
        check(libraries.isNotEmpty()) { "No libraries found" }
        val bad = libraries.filterValues { names -> names.none { name -> allowed.any { it in name.lowercase() } } }
        if (bad.isNotEmpty()) throw GradleException("Libraries without an allowed licence:\n" + bad.entries.joinToString("\n") { "  ${it.key}: ${it.value}" })
        val counts = libraries.values.groupingBy { it.first() }.eachCount()
        logger.lifecycle("${libraries.size} libraries: $counts")
    }
}
